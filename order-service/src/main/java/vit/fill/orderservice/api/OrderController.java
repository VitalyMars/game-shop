package vit.fill.orderservice.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import vit.fill.orderservice.domain.OrderPaymentRequest;
import vit.fill.orderservice.domain.OrderProcessor;
import vit.fill.orderservice.domain.db.OrderEntityMapper;
import vit.fill.commonlibs.order.OrderDto;
@Slf4j
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderProcessor service;
    private final OrderEntityMapper mapper;

    @PostMapping
    public OrderDto create(
            @RequestBody vit.fill.commonlibs.order.CreateOrderRequestDto requestDto
    ){
        log.info("Creating order for customer with id = {}", requestDto.customerId());
        var saved = service.create(requestDto);
        return mapper.toOrderDto(saved);
    }

    @GetMapping("/{id}")
    public vit.fill.commonlibs.order.OrderDto get(
            @PathVariable Long id
    ){
        log.info("Retrieving order with id = {}", id);
        var found = service.getOrderOrThrow(id);
        return mapper.toOrderDto(found);
    }

    @PostMapping("/pay")
    public OrderDto paymentCre(
            @RequestBody OrderPaymentRequest request
    ){
        var entity = service.processPayment(request);
        return mapper.toOrderDto(entity);
    }
}
