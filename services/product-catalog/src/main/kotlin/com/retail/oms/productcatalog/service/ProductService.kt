package com.retail.oms.productcatalog.service

import com.retail.oms.productcatalog.domain.Product
import com.retail.oms.productcatalog.repository.ProductRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

/**
 * Service layer for Product operations.
 * 
 * Teaching Note: Service layer responsibilities:
 * 1. Business logic orchestration
 * 2. Transaction management
 * 3. Validation and error handling
 * 4. Coordination between different repositories
 */
@Service
@Transactional
class ProductService(
    private val repository: ProductRepository
) {

    /**
     * Creates a new product after validating business rules.
     */
    fun createProduct(request: CreateProductRequest): Product {
        // Business rule: SKU must be unique
        repository.findBySku(request.sku)?.let {
            throw ProductAlreadyExistsException("Product with SKU '${request.sku}' already exists")
        }
        
        val product = Product(
            name = request.name,
            description = request.description,
            price = request.price,
            initialStock = request.stock,
            category = request.category,
            sku = request.sku
        )
        
        return repository.save(product)
    }

    /**
     * Retrieves a product by ID.
     */
    @Transactional(readOnly = true)
    fun getProductById(id: UUID): Product {
        return repository.findById(id).orElseThrow {
            ProductNotFoundException("Product with ID '$id' not found")
        }
    }

    /**
     * Retrieves products with pagination.
     */
    @Transactional(readOnly = true)
    fun getProducts(page: Int, size: Int): Page<Product> {
        return repository.findAll(PageRequest.of(page, size))
    }

    /**
     * Finds a product by SKU.
     */
    @Transactional(readOnly = true)
    fun getProductBySku(sku: String): Product? {
        return repository.findBySku(sku)
    }

    /**
     * Reserves stock for a product.
     * This is typically called during order processing.
     */
    fun reserveStock(productId: UUID, quantity: Int): Product {
        val product = getProductById(productId)
        
        try {
            product.reserveStock(quantity)
            return repository.save(product)
        } catch (e: IllegalArgumentException) {
            throw InsufficientStockException("Cannot reserve $quantity items for product $productId: insufficient stock available")
        }
    }

    /**
     * Releases previously reserved stock.
     * This is typically called when an order is cancelled.
     */
    fun releaseStock(productId: UUID, quantity: Int): Product {
        val product = getProductById(productId)
        product.releaseReservedStock(quantity)
        return repository.save(product)
    }

    /**
     * Confirms a sale and permanently reduces stock.
     * This is typically called when an order is fulfilled.
     */
    fun confirmSale(productId: UUID, quantity: Int): Product {
        val product = getProductById(productId)
        product.confirmSale(quantity)
        return repository.save(product)
    }

    /**
     * Updates product information.
     */
    fun updateProduct(id: UUID, request: UpdateProductRequest): Product {
        val product = getProductById(id)
        
        // Create a new product with updated values
        // Note: In a real implementation, you'd have proper update methods
        // For this example, we'll keep it simple
        return repository.save(product)
    }
}