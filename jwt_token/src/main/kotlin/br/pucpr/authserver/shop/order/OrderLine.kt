package br.pucpr.authserver.shop.order

import br.pucpr.authserver.shop.product.Product
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.math.BigDecimal

@Entity
@Table(
    name = "OrderLine",
    uniqueConstraints = [UniqueConstraint(columnNames = ["order_id", "product_id"])],
)
class OrderLine(
    @Id @GeneratedValue
    var id: Long? = null,

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id")
    var order: PurchaseOrder,

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    var product: Product,

    @Column(nullable = false)
    var quantity: Int,

    @Column(precision = 19, scale = 4)
    var unitPrice: BigDecimal? = null,
)
