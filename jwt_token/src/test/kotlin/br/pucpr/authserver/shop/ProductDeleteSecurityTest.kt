package br.pucpr.authserver.shop

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext

@SpringBootTest
class ProductDeleteSecurityTest {

    @Autowired
    private lateinit var context: WebApplicationContext

    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply<DefaultMockMvcBuilder>(springSecurity())
            .build()
    }

    private val mapper = ObjectMapper()

    @Test
    fun `delete product without token returns 401`() {
        val id = createProductAndGetId()
        mockMvc.perform(
            delete("/api/products/$id").contextPath("/api"),
        ).andExpect(status().isUnauthorized)
    }

    @Test
    fun `delete product with valid bearer returns 204`() {
        val id = createProductAndGetId()
        val token = loginToken()
        mockMvc.perform(
            delete("/api/products/$id")
                .contextPath("/api")
                .header("Authorization", "Bearer $token"),
        ).andExpect(status().isNoContent)
    }

    private fun createProductAndGetId(): Long {
        val body = """
            {"name":"Temp Delete Me","description":"t","price":1.50}
        """.trimIndent()
        val res = mockMvc.perform(
            post("/api/products")
                .contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        ).andExpect(status().isCreated).andReturn()
        val node: JsonNode = mapper.readTree(res.response.contentAsString)
        return node.get("id").asLong()
    }

    private fun loginToken(): String {
        val res = mockMvc.perform(
            post("/api/users/login")
                .contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"email":"admin@authserver.com","password":"admin"}"""),
        ).andExpect(status().isOk).andReturn()
        return mapper.readTree(res.response.contentAsString).get("token").asText()
    }
}
