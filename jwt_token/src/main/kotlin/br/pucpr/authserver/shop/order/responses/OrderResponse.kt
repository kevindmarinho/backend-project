package br.pucpr.authserver.shop.order.responses

import br.pucpr.authserver.shop.order.PurchaseOrder
import java.time.Instant

data class OrderResponse(
    val id: Long,
    val customerName: String,
    val createdAt: Instant,
    val lines: List<OrderLineResponse>,
) {
    constructor(o: PurchaseOrder) : this(
        id = o.id!!,
        customerName = o.customerName,
        createdAt = o.createdAt,
        lines = o.lines.map { OrderLineResponse(it) },
    )
}
