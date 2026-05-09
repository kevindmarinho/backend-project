package br.pucpr.authserver.shop.order

import br.pucpr.authserver.shop.order.requests.CreateOrderRequest
import br.pucpr.authserver.shop.order.responses.OrderResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/orders")
class PurchaseOrderController(
    private val orderService: OrderService,
) {
    @PostMapping
    fun create(@RequestBody @Valid req: CreateOrderRequest) =
        orderService.create(req.customerName?.trim().orEmpty())
            .let { OrderResponse(orderService.findByIdWithLines(it.id!!)) }
            .let { ResponseEntity.status(HttpStatus.CREATED).body(it) }

    @GetMapping
    fun list(
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) dir: String?,
        @RequestParam(required = false) customerName: String?,
    ) = orderService.list(sort, dir, customerName)
        .map { OrderResponse(orderService.findByIdWithLines(it.id!!)) }
        .let { ResponseEntity.ok(it) }

    @GetMapping("/{id}")
    fun getById(@PathVariable id: Long) =
        orderService.findByIdWithLines(id)
            .let { OrderResponse(it) }
            .let { ResponseEntity.ok(it) }

    @PutMapping("/{orderId}/products/{productId}")
    fun addOrUpdateProduct(
        @PathVariable orderId: Long,
        @PathVariable productId: Long,
        @RequestParam quantity: Int,
    ) = orderService.addOrUpdateLine(orderId, productId, quantity)
        .let { OrderResponse(it) }
        .let { ResponseEntity.ok(it) }

    @DeleteMapping("/{orderId}/products/{productId}")
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    fun removeProduct(
        @PathVariable orderId: Long,
        @PathVariable productId: Long,
    ): ResponseEntity<Void> {
        orderService.removeLine(orderId, productId)
        return ResponseEntity.noContent().build()
    }
}
