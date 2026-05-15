package com.medlab.order_service.controller;

import com.medlab.order_service.dto.CreateOrderRequest;
import com.medlab.order_service.dto.OrderDetailResponse;
import com.medlab.order_service.dto.OrderResponse;
import com.medlab.order_service.dto.CancelledOrderResponse;
import com.medlab.order_service.entity.Order;
import com.medlab.order_service.enums.OrderStatus;
import com.medlab.order_service.service.OrderService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/addOrder")
    @PreAuthorize("hasAnyAuthority('PATIENT','LAB_TECH')")
    public ResponseEntity<OrderResponse> addOrder(@RequestBody CreateOrderRequest request) {
        OrderResponse response = orderService.createOrder(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/viewOrder/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN','LAB_TECH','PATIENT')")
    public ResponseEntity<?> viewOrder(@PathVariable Long id, Authentication auth) {
        Order order = orderService.getOrderById(id);

        // IDOR guard: patients may only view their own orders
        boolean isPatient = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("PATIENT"));
        if (isPatient) {
            orderService.assertPatientOwnership(order);
        }

        if (order.getStatus() == OrderStatus.CANCELLED) {
            return ResponseEntity.ok(
                    new CancelledOrderResponse(
                            order.getId(),
                            order.getOrderNumber(),
                            order.getStatus().name(),
                            "This order has been cancelled"
                    )
            );
        }
        return ResponseEntity.ok(order);
    }

    @GetMapping("/viewOrderByPatientId")
    @PreAuthorize("hasAuthority('PATIENT')")
    public ResponseEntity<List<Order>> viewOrdersByPatientId() {
        return ResponseEntity.ok(orderService.getOrdersForLoggedInPatient());
    }

    @PostMapping("/collectSample/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN','LAB_TECH')")
    public ResponseEntity<Map<String, String>> collectSample(
            @PathVariable Long id,
            @RequestParam Long collectedBy) {
        orderService.collectSample(id, collectedBy);
        return ResponseEntity.ok(Map.of("message", "Sample collected successfully"));
    }

    @PostMapping("/cancelOrder/{id}")
    @PreAuthorize("hasAnyAuthority('PATIENT','LAB_TECH')")
    public ResponseEntity<Map<String, String>> cancelOrder(@PathVariable Long id, Authentication auth) {
        boolean isPatient = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("PATIENT"));
        if (isPatient) {
            Order order = orderService.getOrderById(id);
            orderService.assertPatientOwnership(order);
        }
        orderService.cancelOrder(id);
        return ResponseEntity.ok(Map.of("message", "Order cancelled successfully"));
    }

    /**
     * Internal endpoint — called by LPS to resolve sampleId → orderId + patientId + testIds.
     * Restricted to ADMIN and LAB_TECH (never called directly by PATIENT).
     */
    @GetMapping("/by-sample/{sampleId}")
    @PreAuthorize("hasAnyAuthority('ADMIN','LAB_TECH')")
    public ResponseEntity<OrderDetailResponse> getOrderBySampleId(@PathVariable Long sampleId) {
        return ResponseEntity.ok(orderService.getOrderBySampleId(sampleId));
    }

    /**
     * Internal endpoint — called by Billing Service to fetch order details using orderId.
     *
     * Billing receives only the orderId (in the billing/generate/{orderId} path).
     * It calls this endpoint to get { patientId, testIds } for:
     *   - invoice calculation (testIds → Inventory Service for prices)
     *   - patient notification (patientId → Patient Service for username)
     *
     * Restricted to ADMIN and LAB_TECH (Billing calls with the forwarded JWT from LPS/ADMIN).
     */
    @GetMapping("/{orderId}/detail")
    @PreAuthorize("hasAnyAuthority('ADMIN','LAB_TECH','PATIENT')")
    public ResponseEntity<OrderDetailResponse> getOrderDetailById(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getOrderDetailById(orderId));
    }

    @GetMapping("/viewAllOrders")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<List<Order>> viewAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    /**
     * Internal endpoint — called by Billing Service after an invoice is PAID.
     * Marks the order as COMPLETED so the admin dashboard active-order count
     * decreases when the full patient lifecycle is done.
     * Idempotent: repeated calls on an already-COMPLETED order are safe.
     */
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyAuthority('ADMIN','PATIENT','LAB_TECH')")
    public ResponseEntity<Map<String, String>> completeOrder(@PathVariable Long id) {
        orderService.completeOrder(id);
        return ResponseEntity.ok(Map.of("message", "Order marked as completed"));
    }
}
