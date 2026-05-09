package br.pucpr.authserver

import br.pucpr.authserver.roles.Role
import br.pucpr.authserver.roles.RoleRepository
import br.pucpr.authserver.shop.product.Product
import br.pucpr.authserver.shop.product.ProductRepository
import br.pucpr.authserver.users.User
import br.pucpr.authserver.users.UserRepository
import java.math.BigDecimal
import org.springframework.context.ApplicationListener
import org.springframework.context.event.ContextRefreshedEvent
import org.springframework.stereotype.Component

@Component
class Bootstrapper(
    val userRepository: UserRepository,
    val roleRepository: RoleRepository,
    val productRepository: ProductRepository,
): ApplicationListener<ContextRefreshedEvent> {
    override fun onApplicationEvent(event: ContextRefreshedEvent) {
        val adminRole =
            roleRepository.findByName("ADMIN") ?:
                roleRepository.save(Role(name = "ADMIN", description = "System Administrator"))

        roleRepository.findByName("PREMIUM") ?:
            roleRepository.save(Role(name = "PREMIUM", description = "Premium User"))

        if (userRepository.findByRole("ADMIN").isEmpty()) {
            val admin = User(
                email = "admin@authserver.com",
                password = "admin",
                name = "Auth Server Administrator"
            )
            admin.roles.add(adminRole)
            userRepository.save(admin)
        }

        if (productRepository.count() == 0L) {
            productRepository.save(
                Product(
                    name = "House Burger",
                    description = "Classic burger with fries",
                    price = BigDecimal("29.90"),
                ),
            )
            productRepository.save(
                Product(
                    name = "Margherita Pizza",
                    description = "Tomato, mozzarella, basil",
                    price = BigDecimal("42.00"),
                ),
            )
        }
    }
}