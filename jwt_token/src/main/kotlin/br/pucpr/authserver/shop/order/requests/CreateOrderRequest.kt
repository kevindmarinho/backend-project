package br.pucpr.authserver.shop.order.requests

import jakarta.validation.constraints.Size

data class CreateOrderRequest(
    @field:Size(max = 200)
    val customerName: String?,
)
