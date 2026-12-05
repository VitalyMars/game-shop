package vit.fill.orderservice.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vit.fill.commonlibs.order.CreateOrderRequestDto;
import vit.fill.commonlibs.order.OrderDto;
import vit.fill.orderservice.domain.OrderPaymentRequest;
import vit.fill.orderservice.domain.OrderProcessor;
import java.net.URI;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderProcessor service;

    @PostMapping
    public ResponseEntity<OrderDto> create(@Valid @RequestBody CreateOrderRequestDto request) {
        var order = service.create(request);
        return ResponseEntity.created(URI.create("/orders/" + order.id())).body(order);
    }

    @GetMapping("/{id}")
    public OrderDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/pay")
    public OrderDto pay(@Valid @RequestBody OrderPaymentRequest request) {
        return service.processPayment(request);
    }
}
