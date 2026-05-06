package vit.fill.orderservice.domain.db;


import vit.fill.commonlibs.order.CreateOrderRequestDto;
import vit.fill.commonlibs.order.OrderDto;
import org.mapstruct.*;

@Mapper(unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE, componentModel = "spring")
public interface OrderEntityMapper {
    OrderEntity toEntity(CreateOrderRequestDto requestDto);

    @AfterMapping
    default void linkGames(@MappingTarget OrderEntity orderEntity) {
        orderEntity.getGames().forEach(game -> game.setOrder(orderEntity));
    }

    OrderDto toOrderDto(OrderEntity orderEntity);
}