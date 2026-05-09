package br.pucpr.authserver.shop.product

import br.pucpr.authserver.exceptions.BadRequestException
import br.pucpr.authserver.exceptions.NotFoundException
import br.pucpr.authserver.shop.product.requests.UpdateProductRequest
import br.pucpr.authserver.users.SortDir
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import java.math.BigDecimal

@Service
class ProductService(
    private val repository: ProductRepository,
) {
    fun insert(product: Product): Product =
        repository.save(product).also { log.info("Product {} created", it.id) }

    fun findById(id: Long): Product =
        repository.findByIdOrNull(id) ?: throw NotFoundException(id)

    fun list(
        sort: String?,
        dir: String?,
        name: String?,
        minPrice: BigDecimal?,
        maxPrice: BigDecimal?,
    ): List<Product> {
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw BadRequestException("minPrice cannot be greater than maxPrice")
        }
        val sortField = ProductSortField.parse(sort ?: "id")
        val ascending = SortDir.find(dir ?: "ASC") == SortDir.ASC
        val spec = ProductSpecifications.withFilters(name, minPrice, maxPrice)
        val pageSort = ProductSpecifications.toSort(sortField, ascending)
        return repository.findAll(spec, pageSort)
    }

    @Transactional
    fun update(id: Long, req: UpdateProductRequest): Product {
        val p = findById(id)
        var changed = false
        req.name?.takeIf { it.isNotBlank() }?.let {
            if (p.name != it) {
                p.name = it
                changed = true
            }
        }
        req.description?.let {
            if (p.description != it) {
                p.description = it
                changed = true
            }
        }
        req.price?.let {
            if (p.price.compareTo(it) != 0) {
                p.price = it
                changed = true
            }
        }
        if (!changed) {
            throw BadRequestException("No changes provided")
        }
        return repository.save(p).also { log.info("Product {} updated", id) }
    }

    fun delete(id: Long) {
        val p = findById(id)
        repository.delete(p)
        log.warn("Product {} deleted", id)
    }

    companion object {
        private val log = LoggerFactory.getLogger(ProductService::class.java)
    }
}
