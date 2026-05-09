package br.pucpr.authserver.shop.order.responses

import br.pucpr.authserver.shop.order.OrderLine
import java.math.BigDecimal

data class OrderLineResponse(
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal?,
) {
    constructor(line: OrderLine) : this(
        productId = line.product.id!!,
        productName = line.product.name,
        quantity = line.quantity,
        unitPrice = line.unitPrice,
    )
}
