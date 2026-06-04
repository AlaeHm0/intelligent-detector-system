package ma.supmti.ids.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the RabbitMQ topology (exchange, durable queue + dead-letter queue,
 * binding) and JSON serialization. Names come from {@link AppProperties.Messaging}.
 */
@Configuration
public class RabbitMQConfig {

    public static final String DLQ_SUFFIX = ".dlq";

    private final AppProperties.Messaging props;

    public RabbitMQConfig(AppProperties appProperties) {
        this.props = appProperties.messaging();
    }

    @Bean
    public TopicExchange readingsExchange() {
        return new TopicExchange(props.exchange(), true, false);
    }

    /** Main work queue; failed messages are routed to the dead-letter queue. */
    @Bean
    public Queue readingsQueue() {
        return QueueBuilder.durable(props.queue())
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", props.queue() + DLQ_SUFFIX)
                .build();
    }

    @Bean
    public Queue readingsDeadLetterQueue() {
        return QueueBuilder.durable(props.queue() + DLQ_SUFFIX).build();
    }

    @Bean
    public Binding readingsBinding() {
        return BindingBuilder.bind(readingsQueue())
                .to(readingsExchange())
                .with(props.routingKey());
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
