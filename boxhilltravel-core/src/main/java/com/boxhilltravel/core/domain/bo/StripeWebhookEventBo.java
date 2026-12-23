package com.boxhilltravel.core.domain.bo;

import com.boxhilltravel.core.domain.StripeWebhookEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Stripe webhook event query business object (#238 B8).
 */
@Data
@AutoMapper(target = StripeWebhookEvent.class, reverseConvertGenerate = false)
public class StripeWebhookEventBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** PENDING | PROCESSING | SUCCEEDED | FAILED | DEAD */
    private String processStatus;

    private String eventType;

    private String eventId;

}
