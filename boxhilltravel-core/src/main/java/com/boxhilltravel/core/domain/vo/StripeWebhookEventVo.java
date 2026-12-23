package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.StripeWebhookEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Stripe webhook event view object (#238 B8), for the admin webhook inbox screen. Excludes the
 * raw payload, which can be large and is only needed for deep debugging, not the list view.
 */
@Data
@AutoMapper(target = StripeWebhookEvent.class)
public class StripeWebhookEventVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String eventId;

    private String eventType;

    private String objectId;

    private String processStatus;

    private String errorMessage;

    private Integer attempts;

    private LocalDateTime receivedAt;

    private LocalDateTime processedAt;

}
