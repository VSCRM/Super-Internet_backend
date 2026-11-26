package net.superinternet.backend.dto;

// Where the frontend sends the client to pay: the bank's payment page
public record CheckoutResponse(String paymentUrl) {}
