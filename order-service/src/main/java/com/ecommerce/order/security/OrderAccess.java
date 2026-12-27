package com.ecommerce.order.security;

import com.ecommerce.common.security.AccessRules;
import com.ecommerce.order.repository.OrderRepository;
import org.springframework.stereotype.Component;

/** Tells {@code @PreAuthorize} whether an order belongs to the logged-in user. */
@Component("orderAccess")
public class OrderAccess {

    /** For methods with an {@code orderId} parameter. */
    public static final String OWNER_OR_STAFF =
            AccessRules.STAFF + " or @orderAccess.isOwner(#orderId, authentication.name)";

    private final OrderRepository orderRepository;

    public OrderAccess(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /** False for unknown orders too, so a refusal does not reveal which orders exist. */
    public boolean isOwner(String orderId, String email) {
        return orderRepository.findById(orderId)
                .filter(order -> email.equalsIgnoreCase(order.getUserEmail()))
                .isPresent();
    }
}
