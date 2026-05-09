package br.pucpr.authserver.shop.product

import br.pucpr.authserver.exceptions.BadRequestException
import jakarta.persistence.criteria.Predicate
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import java.math.BigDecimal

enum class ProductSortField {
    ID, NAME, PRICE;

    companion object {
        fun parse(raw: String) =
            when (raw.lowercase()) {
                "id" -> ID
                "name" -> NAME
                "price" -> PRICE
                else -> throw BadRequestException("Unknown product sort field: $raw (use id, name, price)")
            }
    }
}

object ProductSpecifications {
    fun withFilters(
        nameContains: String?,
        minPrice: BigDecimal?,
        maxPrice: BigDecimal?,
    ): Specification<Product> =
        Specification { root, _, cb ->
            val preds = mutableListOf<Predicate>()
            nameContains?.takeIf { it.isNotBlank() }?.let { n ->
                preds += cb.like(cb.lower(root.get("name")), "%${n.lowercase()}%")
            }
            minPrice?.let { preds += cb.ge(root.get("price"), it) }
            maxPrice?.let { preds += cb.le(root.get("price"), it) }
            if (preds.isEmpty()) cb.conjunction() else cb.and(*preds.toTypedArray())
        }

    fun toSort(field: ProductSortField, ascending: Boolean): Sort {
        val prop = when (field) {
            ProductSortField.ID -> "id"
            ProductSortField.NAME -> "name"
            ProductSortField.PRICE -> "price"
        }
        return Sort.by(if (ascending) Sort.Direction.ASC else Sort.Direction.DESC, prop)
    }
}
