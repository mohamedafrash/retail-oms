package com.retail.oms.productcatalog.config

import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.common.serialization.StringDeserializer
import org.apache.kafka.common.serialization.StringSerializer
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory
import org.springframework.kafka.core.*

/**
 * Kafka configuration for Product Catalog Service.
 * 
 * Teaching Note: This service both publishes its own events and listens to Order events,
 * demonstrating bidirectional event-driven communication.
 */
@Configuration
class KafkaConfig {

    @Value("\${spring.kafka.bootstrap-servers:localhost:9092}")
    private lateinit var bootstrapServers: String

    @Value("\${spring.kafka.consumer.group-id:product-catalog-service}")
    private lateinit var groupId: String

    /**
     * Producer configuration for publishing product events.
     */
    @Bean
    fun producerFactory(): ProducerFactory<String, String> {
        val configProps = mapOf(
            ProducerConfig.BOOTSTRAP_SERVERS_CONFIG to bootstrapServers,
            ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG to StringSerializer::class.java,
            ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG to StringSerializer::class.java,
            // Reliability settings for production
            ProducerConfig.ACKS_CONFIG to "all", // Wait for all replicas to acknowledge
            ProducerConfig.RETRIES_CONFIG to 3,
            ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG to true, // Prevent duplicate events
            // Performance settings
            ProducerConfig.BATCH_SIZE_CONFIG to 16384,
            ProducerConfig.LINGER_MS_CONFIG to 5
        )
        return DefaultKafkaProducerFactory(configProps)
    }

    /**
     * Kafka template for sending messages.
     */
    @Bean
    fun kafkaTemplate(): KafkaTemplate<String, String> {
        return KafkaTemplate(producerFactory())
    }

    /**
     * Consumer configuration for listening to order events.
     */
    @Bean
    fun consumerFactory(): ConsumerFactory<String, String> {
        val configProps = mapOf(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to bootstrapServers,
            ConsumerConfig.GROUP_ID_CONFIG to groupId,
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
            // Reliability settings
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest", // Process all events from beginning
            ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG to false, // Manual commit for better reliability
            ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG to 30000,
            ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG to 10000,
            // Performance settings
            ConsumerConfig.MAX_POLL_RECORDS_CONFIG to 100,
            ConsumerConfig.FETCH_MIN_BYTES_CONFIG to 1024
        )
        return DefaultKafkaConsumerFactory(configProps)
    }

    /**
     * Kafka listener container factory.
     */
    @Bean
    fun kafkaListenerContainerFactory(): ConcurrentKafkaListenerContainerFactory<String, String> {
        val factory = ConcurrentKafkaListenerContainerFactory<String, String>()
        factory.consumerFactory = consumerFactory()
        
        // Container settings for reliability
        factory.containerProperties.ackMode = org.springframework.kafka.listener.ContainerProperties.AckMode.MANUAL_IMMEDIATE
        factory.setConcurrency(2) // Multiple threads for inventory processing
        
        // Error handling with retry logic
        factory.setCommonErrorHandler(
            org.springframework.kafka.listener.DefaultErrorHandler(
                org.springframework.util.backoff.FixedBackOff(1000L, 3L) // Retry 3 times with 1s delay
            )
        )
        
        return factory
    }
}