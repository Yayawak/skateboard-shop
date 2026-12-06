package com.skateshop.ordering.application;

import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.money.Money;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.domain.Payment;
import com.skateshop.ordering.domain.PaymentStatus;
import com.skateshop.ordering.infra.OrderRepository;
import com.skateshop.ordering.infra.PaymentRepository;
import com.skateshop.storage.application.FileStorage;
import com.skateshop.storage.application.FileTypeSniffer;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** UC-09 submit slip, UC-22 review payment. */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final OrderSupport support;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final InventoryService inventory;
    private final FileStorage storage;
    private final ShopProperties props;
    private final Clock clock;

    public PaymentService(OrderSupport support, OrderRepository orders, PaymentRepository payments,
                          InventoryService inventory, FileStorage storage, ShopProperties props, Clock clock) {
        this.support = support;
        this.orders = orders;
        this.payments = payments;
        this.inventory = inventory;
        this.storage = storage;
        this.props = props;
        this.clock = clock;
    }

    /** UC-09: customer uploads the transfer slip. */
    @Transactional
    public void submitProof(Long userId, String orderNumber, MultipartFile file, BigDecimal declaredAmount,
                            Instant transferredAt) {
        Order order = support.lockForCustomer(orderNumber, userId);
        Payment payment = support.livePayment(order)
                .filter(p -> p.getStatus() == PaymentStatus.PENDING)
                .orElseThrow(() -> new DomainException("error.payment.notAwaiting"));
        Instant now = Instant.now(clock);
        order.submitPaymentProof(now, "customer:" + userId); // checks window + state before storing anything
        String key = storage.storePrivate(file, "proofs").key();
        payment.submitProof(key, declaredAmount == null ? null : new Money(declaredAmount), transferredAt);
        log.info("Payment proof submitted for {}", orderNumber);
    }

    /** UC-22 verify: payment VERIFIED → order PAID → reserved stock committed. Exactly once (T-04). */
    @Transactional
    public void verify(Long adminId, String orderNumber, Long expectedVersion) {
        Order order = support.lockForAdmin(orderNumber, expectedVersion);
        Instant now = Instant.now(clock);
        Payment payment = support.livePayment(order)
                .filter(p -> p.getStatus() == PaymentStatus.PROOF_SUBMITTED)
                .orElseThrow(() -> new DomainException("error.payment.notReviewable"));
        order.markPaid(now, "admin:" + adminId); // throws if not PAYMENT_REVIEW
        payment.verify(adminId, now);
        inventory.commit(OrderSupport.stockLines(order), orderNumber, adminId);
        log.info("Payment verified for {} by admin {}", orderNumber, adminId);
    }

    /** UC-22 reject: keep the rejected attempt, open a fresh one, give the customer a new window (BR-10). */
    @Transactional
    public void reject(Long adminId, String orderNumber, Long expectedVersion, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new DomainException("error.payment.reasonRequired");
        }
        Order order = support.lockForAdmin(orderNumber, expectedVersion);
        Instant now = Instant.now(clock);
        Payment payment = support.livePayment(order)
                .filter(p -> p.getStatus() == PaymentStatus.PROOF_SUBMITTED)
                .orElseThrow(() -> new DomainException("error.payment.notReviewable"));
        order.rejectPayment(reason.trim(), now, props.order().paymentWindow(), "admin:" + adminId);
        payment.reject(reason.trim(), adminId, now);
        payments.saveAndFlush(payment); // free the "one live payment" unique slot before inserting the new one
        payments.save(Payment.pending(order, now));
        log.info("Payment rejected for {}: {}", orderNumber, reason);
    }

    public record ProofFile(Resource resource, String contentType) {}

    /** Slip image for its owner or an admin only (FR-PAY-06). */
    @Transactional(readOnly = true)
    public ProofFile proof(String orderNumber, Long paymentId, Long userId, boolean admin) {
        Order order = (admin ? orders.findByOrderNumber(orderNumber)
                : orders.findByOrderNumberAndUserId(orderNumber, userId))
                .orElseThrow(() -> new NotFoundException("order"));
        Payment payment = payments.findById(paymentId)
                .filter(p -> p.getOrder().getId().equals(order.getId()) && p.getProofKey() != null)
                .orElseThrow(() -> new NotFoundException("proof"));
        return new ProofFile(storage.load(payment.getProofKey()),
                FileTypeSniffer.contentTypeForKey(payment.getProofKey()));
    }
}
