package com.retail.oms.common.domain

import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.*

/**
 * Base entity that all domain entities should extend.
 * Provides common fields like ID, audit timestamps.
 * 
 * Teaching Note: This follows the DRY principle and ensures
 * consistent entity structure across all services.
 */
@MappedSuperclass
abstract class BaseEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    val id: UUID = UUID.randomUUID()
    
    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
    
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now()
        protected set
    
    @Version
    @Column(name = "version")
    var version: Long = 0
        protected set
    
    /**
     * Updates the updatedAt timestamp.
     * Should be called before saving entity changes.
     */
    @PreUpdate
    protected fun updateTimestamp() {
        updatedAt = LocalDateTime.now()
    }
    
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        
        other as BaseEntity
        return id == other.id
    }
    
    override fun hashCode(): Int = id.hashCode()
    
    override fun toString(): String {
        return "${this::class.simpleName}(id=$id, createdAt=$createdAt, updatedAt=$updatedAt, version=$version)"
    }
}