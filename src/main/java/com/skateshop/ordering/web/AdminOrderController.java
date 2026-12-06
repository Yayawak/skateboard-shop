package com.skateshop.ordering.web;

import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import com.skateshop.ordering.application.DashboardService;
import com.skateshop.ordering.application.FulfillmentService;
import com.skateshop.ordering.application.OrderQueryService;
import com.skateshop.ordering.application.PaymentService;
import com.skateshop.ordering.domain.Carrier;
import com.skateshop.ordering.domain.OrderStatus;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Back-office order desk: dashboard, list with status tabs, and the order page whose action panel only offers what
 * the state machine allows. Every action carries the version the admin saw (stale screen → refused).
 */
@Controller
class AdminOrderController {

    private final DashboardService dashboard;
    private final OrderQueryService queries;
    private final PaymentService payments;
    private final FulfillmentService fulfillment;
    private final Messages messages;

    AdminOrderController(DashboardService dashboard, OrderQueryService queries, PaymentService payments,
                         FulfillmentService fulfillment, Messages messages) {
        this.dashboard = dashboard;
        this.queries = queries;
        this.payments = payments;
        this.fulfillment = fulfillment;
        this.messages = messages;
    }

    @GetMapping("/admin")
    String dashboard(Model model) {
        model.addAttribute("d", dashboard.load());
        model.addAttribute("nav", "dashboard");
        return "admin/dashboard";
    }

    @GetMapping("/admin/orders")
    String orders(@RequestParam(required = false) String status, @RequestParam(required = false) String q,
                  @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", queries.listForAdmin(status, q, Math.max(page, 0)));
        model.addAttribute("counts", queries.countsByStatus());
        model.addAttribute("status", status);
        model.addAttribute("q", q);
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("nav", "orders");
        return "admin/orders/list";
    }

    @GetMapping("/admin/orders/{orderNumber}")
    String order(@PathVariable String orderNumber, Model model) {
        model.addAttribute("order", queries.getForAdmin(orderNumber));
        model.addAttribute("carriers", Carrier.values());
        model.addAttribute("today", LocalDate.now(com.skateshop.common.time.ThaiTime.ZONE));
        model.addAttribute("nav", "orders");
        return "admin/orders/detail";
    }

    @PostMapping("/admin/orders/{orderNumber}/payment/verify")
    String verify(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                  @RequestParam long version, RedirectAttributes attrs) {
        payments.verify(me.getId(), orderNumber, version);
        Flash.success(attrs, messages.get("admin.order.verified"));
        return back(orderNumber);
    }

    @PostMapping("/admin/orders/{orderNumber}/payment/reject")
    String reject(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                  @RequestParam long version, @RequestParam String reason, RedirectAttributes attrs) {
        payments.reject(me.getId(), orderNumber, version, reason);
        Flash.success(attrs, messages.get("admin.order.rejected"));
        return back(orderNumber);
    }

    @PostMapping("/admin/orders/{orderNumber}/processing")
    String processing(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                      @RequestParam long version, RedirectAttributes attrs) {
        fulfillment.startProcessing(me.getId(), orderNumber, version);
        Flash.success(attrs, messages.get("admin.order.processing"));
        return back(orderNumber);
    }

    @PostMapping("/admin/orders/{orderNumber}/shipment")
    String ship(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                @RequestParam long version, @RequestParam Carrier carrier, @RequestParam String trackingNumber,
                @RequestParam(required = false) LocalDate shippedOn, RedirectAttributes attrs) {
        fulfillment.ship(me.getId(), orderNumber, version, carrier, trackingNumber, shippedOn);
        Flash.success(attrs, messages.get("admin.order.shipped"));
        return back(orderNumber);
    }

    @PostMapping("/admin/orders/{orderNumber}/shipment/correct")
    String correctTracking(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                           @RequestParam Carrier carrier, @RequestParam String trackingNumber,
                           RedirectAttributes attrs) {
        fulfillment.correctTracking(me.getId(), orderNumber, carrier, trackingNumber);
        Flash.success(attrs, messages.get("admin.saved"));
        return back(orderNumber);
    }

    @PostMapping("/admin/orders/{orderNumber}/complete")
    String complete(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                    @RequestParam long version, RedirectAttributes attrs) {
        fulfillment.complete(me.getId(), orderNumber, version);
        Flash.success(attrs, messages.get("admin.order.completed"));
        return back(orderNumber);
    }

    @PostMapping("/admin/orders/{orderNumber}/cancel")
    String cancel(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable String orderNumber,
                  @RequestParam long version, @RequestParam String reason, RedirectAttributes attrs) {
        fulfillment.cancel(me.getId(), orderNumber, version, reason);
        Flash.success(attrs, messages.get("admin.order.cancelled"));
        return back(orderNumber);
    }

    private static String back(String orderNumber) {
        return "redirect:/admin/orders/" + orderNumber;
    }
}
