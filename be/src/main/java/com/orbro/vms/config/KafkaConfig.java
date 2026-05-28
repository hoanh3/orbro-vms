package com.orbro.vms.config;

import com.orbro.vms.dto.CameraEventDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Cấu hình Kafka topics, producer và consumer cho hệ thống VMS.
 * - camera-events: Sự kiện thêm/sửa/xóa/đổi trạng thái camera.
 * - camera-alerts: Cảnh báo sự cố nghiêm trọng (mất kết nối).
 * - camera-events.DLT / camera-alerts.DLT: Dead Letter Topics cho failed messages.
 */
@Configuration
@Slf4j
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    // ─── TOPICS ─────────────────────────────────────────────────────

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, CameraEventDTO> kafkaListenerContainerFactory(
            ConsumerFactory<String, CameraEventDTO> consumerFactory,
            KafkaTemplate<String, CameraEventDTO> template) {

        ConcurrentKafkaListenerContainerFactory<String, CameraEventDTO> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);

        // Error handler: retry 2 lần với 1s delay, sau đó gửi sang DLQ
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(template) {
                    @Override
                    public void accept(ConsumerRecord<?, ?> record, Exception ex) {
                        log.error("DLQ: message failed after retries — topic={}, partition={}, offset={}, error={}",
                                record.topic(), record.partition(), record.offset(), ex.getMessage());
                        super.accept(record, ex);
                    }
                },
                new FixedBackOff(1000L, 2L)  // 1s delay, max 2 retries
        );

        // Don't retry deserialization errors — message is permanently malformed
//        errorHandler.addNotRetryableExceptions(
//                org.springframework.kafka.support.serializer.JsonParseException.class,
//                com.fasterxml.jackson.core.JsonParseException.class
//        );

        factory.setCommonErrorHandler(errorHandler);
        return factory;
    }

    @Bean
    public NewTopic cameraEventsTopic() {
        return TopicBuilder.name("camera-events")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic cameraAlertsTopic() {
        return TopicBuilder.name("camera-alerts")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic cameraEventsDltTopic() {
        return TopicBuilder.name("camera-events.DLT")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic cameraAlertsDltTopic() {
        return TopicBuilder.name("camera-alerts.DLT")
                .partitions(1)
                .replicas(1)
                .build();
    }
}