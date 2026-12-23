package com.boxhilltravel.core.mapper;

import com.boxhilltravel.core.domain.StripeWebhookEvent;
import com.boxhilltravel.core.domain.vo.StripeWebhookEventVo;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * Stripe webhook event mapper.
 */
public interface StripeWebhookEventMapper extends BaseMapperPlus<StripeWebhookEvent, StripeWebhookEventVo> {
}
