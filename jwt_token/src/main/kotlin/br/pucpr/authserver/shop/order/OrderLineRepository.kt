package br.pucpr.authserver.shop.order

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface OrderLineRepository : JpaRepository<OrderLine, Long> {
    fun findByOrder_IdAndProduct_Id(orderId: Long, productId: Long): OrderLine?
}
