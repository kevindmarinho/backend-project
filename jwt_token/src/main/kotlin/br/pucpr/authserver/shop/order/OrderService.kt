package br.pucpr.authserver.shop.order

import br.pucpr.authserver.exceptions.BadRequestException
import br.pucpr.authserver.exceptions.NotFoundException
import br.pucpr.authserver.shop.product.ProductService
import br.pucpr.authserver.users.SortDir
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service

@Service
class OrderService(
    private val orderRepository: PurchaseOrderRepository,
    private val lineRepository: OrderLineRepository,
    private val productService: ProductService,
) {
    fun create(customerName: String): PurchaseOrder =
        orderRepository.save(
            PurchaseOrder(customerName = customerName.trim()),
        ).also { log.info("Order {} created", it.id) }

    fun findById(id: Long): PurchaseOrder =
        orderRepository.findByIdOrNull(id) ?: throw NotFoundException(id)

    @Transactional
    fun findByIdWithLines(id: Long): PurchaseOrder {
        val o = findById(id)
        o.lines.size // force load
        return o
    }

    fun list(
        sort: String?,
        dir: String?,
        customerName: String?,
    ): List<PurchaseOrder> {
        val sortField = OrderSortField.parse(sort ?: "id")
        val ascending = SortDir.find(dir ?: "ASC") == SortDir.ASC
        val spec = OrderSpecifications.withFilters(customerName)
        val sortObj = OrderSpecifications.toSort(sortField, ascending)
        return orderRepository.findAll(spec, sortObj)
    }

    @Transactional
    fun addOrUpdateLine(orderId: Long, productId: Long, quantity: Int): PurchaseOrder {
        if (quantity <= 0) {
            throw BadRequestException("quantity must be greater than zero")
        }
        val order = findById(orderId)
        val product = productService.findById(productId)
        val existing = lineRepository.findByOrder_IdAndProduct_Id(orderId, productId)
        if (existing != null) {
            existing.quantity = quantity
            existing.unitPrice = product.price
            lineRepository.save(existing)
            log.info("Order {} line product {} updated qty {}", orderId, productId, quantity)
        } else {
            val line = OrderLine(
                order = order,
                product = product,
                quantity = quantity,
                unitPrice = product.price,
            )
            order.lines.add(line)
            orderRepository.save(order)
            log.info("Order {} line product {} added qty {}", orderId, productId, quantity)
        }
        return findByIdWithLines(orderId)
    }

    @Transactional
    fun removeLine(orderId: Long, productId: Long) {
        findById(orderId)
        val line = lineRepository.findByOrder_IdAndProduct_Id(orderId, productId)
            ?: throw NotFoundException("Line for product $productId in order $orderId not found")
        lineRepository.delete(line)
        log.warn("Order {} line product {} removed", orderId, productId)
    }

    companion object {
        private val log = LoggerFactory.getLogger(OrderService::class.java)
    }
}
