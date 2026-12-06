package com.skateshop.ordering.web;

import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.error.BusinessException;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.common.time.ThaiTime;
import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import com.skateshop.ordering.application.CustomerOrderService;
import com.skateshop.ordering.application.OrderDetailView;
import com.skateshop.ordering.application.OrderQueryService;
import com.skateshop.ordering.application.PaymentService;
import com.skateshop.ordering.application.PromptPayQr;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** UC-09 pay, UC-10 track, UC-11 cancel. Every lookup is owner-scoped (404 otherwise). */
@Controller
class CustomerOrderController {

    private final OrderQueryService queries;
    private final PaymentService payments;
    private final CustomerOrderService customerOrders;
    private final PromptPayQr qr;
    private final ShopProperties props;
    private final Messages messages;

    CustomerOrderController(OrderQueryService queries, PaymentService payments, CustomerOrderService customerOrders,
                            PromptPayQr qr, ShopProperties props, Messages messages) {
        this.queries = queries;
        this.payments = payments;
        this.customerOrders = customerOrders;
        this.qr = qr;
        this.props = props;
        this.messages = messages;
    }

    @GetMapping("/account/orders")
    String orders(@AuthenticationPrincipal ShopUserPrincipal me, @RequestParam(required = false) String group,
                  @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", queries.listForCustomer(me.getId(), group, Math.max(page, 0)));
        model.addAttribute("group", group);
        model.addAttribute("section", "orders");
        return "account/orders";
    }

    @GetMapping("/account/orders/{orderNumber}")
    String order(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber, Model model) {
        model.addAttribute("order", queries.getForCustomer(orderNumber, me.getId()));
        model.addAttribute("section", "orders");
        return "account/order";
    }

    @GetMapping("/orders/{orderNumber}/pay")
    String pay(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber, Model model) {
        OrderDetailView order = queries.getForCustomer(orderNumber, me.getId());
        if (!order.canPay()) {
            return "redirect:/account/orders/" + orderNumber;
        }
        model.addAttribute("order", order);
        model.addAttribute("bank", props.bank());
        model.addAttribute("nowInput", new ThaiTime().inputValue(Instant.now()));
        return "storefront/pay";
    }

    @GetMapping("/orders/{orderNumber}/qr.png")
    ResponseEntity<byte[]> qr(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber) {
        OrderDetailView order = queries.getForCustomer(orderNumber, me.getId());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(qr.png(order.total(), 480));
    }

    @PostMapping("/orders/{orderNumber}/payment-proof")
    String submitProof(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                       @RequestParam("slip") MultipartFile slip,
                       @RequestParam(required = false) BigDecimal amount,
                       @RequestParam(required = false) String transferredAt, RedirectAttributes attrs) {
        try {
            payments.submitProof(me.getId(), orderNumber, slip, amount, parseLocal(transferredAt));
            Flash.success(attrs, messages.get("pay.received"));
            return "redirect:/account/orders/" + orderNumber;
        } catch (BusinessException e) {
            Flash.error(attrs, messages.of(e));
            return "redirect:/orders/" + orderNumber + "/pay";
        }
    }

    @GetMapping("/orders/{orderNumber}/payments/{paymentId}/proof")
    ResponseEntity<Resource> proof(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                                   @PathVariable Long paymentId) {
        PaymentService.ProofFile file = payments.proof(orderNumber, paymentId, me.getId(), me.isAdmin());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .body(file.resource());
    }

    @PostMapping("/account/orders/{orderNumber}/cancel")
    String cancel(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                  RedirectAttributes attrs) {
        customerOrders.cancel(me.getId(), orderNumber);
        Flash.success(attrs, messages.get("order.cancelled"));
        return "redirect:/account/orders/" + orderNumber;
    }

    @PostMapping("/account/orders/{orderNumber}/reorder")
    String reorder(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber) {
        customerOrders.reorder(me.getId(), orderNumber);
        return "redirect:/bag";
    }

    static Instant parseLocal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value).atZone(ThaiTime.ZONE).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
