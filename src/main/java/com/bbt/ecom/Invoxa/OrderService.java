package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class OrderService {
	private final StoreOrderRepository orders;
	private final CartService cart;

	OrderService(StoreOrderRepository orders, CartService cart) {
		this.orders = orders;
		this.cart = cart;
	}

	@Transactional
	OrderView checkout(UserAccount user, String shippingAddress) {
		return cart.checkout(user, shippingAddress);
	}

	@Transactional(readOnly = true)
	List<OrderView> listMine(UserAccount user) {
		return orders.findAllByUser_IdOrderByCreatedAtDesc(user.getId()).stream().map(OrderView::from).toList();
	}

	@Transactional(readOnly = true)
	List<OrderView> listAll() {
		return orders.findAllByOrderByCreatedAtDesc().stream().map(OrderView::from).toList();
	}

	@Transactional
	OrderView updateStatus(long orderId, OrderStatus status) {
		StoreOrder order = orders.findById(orderId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
		order.setStatus(status);
		return OrderView.from(order);
	}
}
