package br.pucpr.authserver.shop.order

import br.pucpr.authserver.exceptions.BadRequestException
import jakarta.persistence.criteria.Predicate
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification

enum class OrderSortField {
    ID, CREATED_AT, CUSTOMER_NAME;

    companion object {
        fun parse(raw: String) =
            when (raw.lowercase()) {
                "id" -> ID
                "createdat", "created_at" -> CREATED_AT
                "customername", "customer_name" -> CUSTOMER_NAME
                else -> throw BadRequestException(
                    "Unknown order sort field: $raw (use id, createdAt, customerName)",
                )
            }
    }
}

object OrderSpecifications {
    fun withFilters(customerNameContains: String?): Specification<PurchaseOrder> =
        Specification { root, _, cb ->
            val preds = mutableListOf<Predicate>()
            customerNameContains?.takeIf { it.isNotBlank() }?.let { n ->
                preds += cb.like(cb.lower(root.get("customerName")), "%${n.lowercase()}%")
            }
            if (preds.isEmpty()) cb.conjunction() else cb.and(*preds.toTypedArray())
        }

    fun toSort(field: OrderSortField, ascending: Boolean): Sort {
        val prop = when (field) {
            OrderSortField.ID -> "id"
            OrderSortField.CREATED_AT -> "createdAt"
            OrderSortField.CUSTOMER_NAME -> "customerName"
        }
        return Sort.by(if (ascending) Sort.Direction.ASC else Sort.Direction.DESC, prop)
    }
}
