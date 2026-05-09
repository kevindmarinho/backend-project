package br.pucpr.authserver.shop.product

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal

@Entity
@Table(name = "Product")
class Product(
    @Id @GeneratedValue
    var id: Long? = null,

    @Column(nullable = false)
    var name: String,

    @Column(length = 2000)
    var description: String = "",

    @Column(nullable = false, precision = 19, scale = 4)
    var price: BigDecimal,
)
