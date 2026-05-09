package br.pucpr.authserver.shop.product

import br.pucpr.authserver.shop.product.requests.CreateProductRequest
import br.pucpr.authserver.shop.product.requests.UpdateProductRequest
import br.pucpr.authserver.shop.product.responses.ProductResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal

@RestController
@RequestMapping("/products")
class ProductController(
    private val productService: ProductService,
) {
    @PostMapping
    fun create(@RequestBody @Valid req: CreateProductRequest) =
        productService.insert(req.toProduct())
            .let { ProductResponse(it) }
            .let { ResponseEntity.status(HttpStatus.CREATED).body(it) }

    @GetMapping
    fun list(
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) dir: String?,
        @RequestParam(required = false) name: String?,
        @RequestParam(required = false) minPrice: BigDecimal?,
        @RequestParam(required = false) maxPrice: BigDecimal?,
    ) = productService.list(sort, dir, name, minPrice, maxPrice)
        .map { ProductResponse(it) }
        .let { ResponseEntity.ok(it) }

    @GetMapping("/{id}")
    fun getById(@PathVariable id: Long) =
        productService.findById(id)
            .let { ProductResponse(it) }
            .let { ResponseEntity.ok(it) }

    @PatchMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @RequestBody @Valid req: UpdateProductRequest,
    ) = productService.update(id, req)
        .let { ProductResponse(it) }
        .let { ResponseEntity.ok(it) }

    @DeleteMapping("/{id}")
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    fun delete(@PathVariable id: Long): ResponseEntity<Void> {
        productService.delete(id)
        return ResponseEntity.noContent().build()
    }
}
