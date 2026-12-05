package vit.fill.deliveryservice.kafka;

import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableScheduling
public class KafkaConfiguration {
    @Bean
    KafkaAdmin.NewTopics topics(@Value("${order-paid-topic}") String paid,
                                @Value("${delivery-assigned-topic}") String assigned) {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(paid).partitions(1).replicas(1).build(),
                TopicBuilder.name(assigned).partitions(1).replicas(1).build(),
                TopicBuilder.name(paid + ".DLT").partitions(1).replicas(1).build(),
                TopicBuilder.name(assigned + ".DLT").partitions(1).replicas(1).build());
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> template) {
        var recoverer = new DeadLetterPublishingRecoverer(template,
                (record, exception) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        return new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2L));
    }
}
