package br.pucpr.authserver.shop.product.responses

import br.pucpr.authserver.shop.product.Product
import java.math.BigDecimal

data class ProductResponse(
    val id: Long,
    val name: String,
    val description: String,
    val price: BigDecimal,
) {
    constructor(p: Product) : this(p.id!!, p.name, p.description, p.price)
}
