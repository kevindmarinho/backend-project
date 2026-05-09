package br.pucpr.authserver.shop.product.requests

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class UpdateProductRequest(
    @field:Size(max = 255)
    val name: String?,

    @field:Size(max = 2000)
    val description: String?,

    @field:DecimalMin(value = "0.0", inclusive = false)
    val price: BigDecimal?,
)
