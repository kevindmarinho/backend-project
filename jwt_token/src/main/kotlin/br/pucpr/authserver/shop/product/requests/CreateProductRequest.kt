package br.pucpr.authserver.shop.product.requests

import br.pucpr.authserver.shop.product.Product
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class CreateProductRequest(
    @field:NotBlank
    @field:Size(max = 255)
    val name: String?,

    @field:Size(max = 2000)
    val description: String?,

    @field:NotNull
    @field:DecimalMin(value = "0.0", inclusive = false)
    val price: BigDecimal?,
) {
    fun toProduct() = Product(
        name = name!!,
        description = description?.trim().orEmpty(),
        price = price!!,
    )
}
