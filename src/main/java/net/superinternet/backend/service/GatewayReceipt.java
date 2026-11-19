package net.superinternet.backend.service;

import net.superinternet.backend.entity.GatewayType;

public record GatewayReceipt(String transactionId, GatewayType gateway) {}
