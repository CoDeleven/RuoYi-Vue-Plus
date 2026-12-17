package com.boxhilltravel.payment.listener;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderExtra;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.payment.event.OrderPaidEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.utils.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

/**
 * Emails the team about a new paid booking after the webhook transaction has committed, so a
 * later failure in that same transaction can never cause an email to go out for a booking that
 * was rolled back.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class OrderPaidEventListener {

    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderExtraMapper extraMapper;
    private final TeamNotificationService teamNotificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOrderPaid(OrderPaidEvent event) {
        if (event == null || event.orderId() == null) {
            return;
        }
        HolidaysOrder order = orderMapper.selectById(event.orderId());
        if (order == null) {
            log.warn("Order {} not found when sending the new-booking team notification", event.orderId());
            return;
        }
        // All free-text order fields come from the customer at checkout, so escape before
        // building the HTML email the team reads.
        String subject = "New booking " + order.getOrderNo() + ": " + StringUtils.defaultIfBlank(order.getTourName(), "Unknown tour")
            + ", " + order.getDepartureDate();
        StringBuilder html = new StringBuilder();
        html.append("<p><strong>Order:</strong> ").append(HtmlUtils.htmlEscape(order.getOrderNo())).append("</p>");
        html.append("<p><strong>Tour:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getTourName(), "-")))
            .append(" (departs ").append(order.getDepartureDate()).append(")</p>");
        html.append("<p><strong>Lead traveller:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "-"))).append("</p>");
        html.append("<p><strong>Email:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactEmail(), "-"))).append("</p>");
        html.append("<p><strong>Phone:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactPhone(), "-"))).append("</p>");
        html.append("<p><strong>Travellers:</strong> ").append(order.getTravelerCount()).append("</p>");
        List<HolidaysOrderExtra> extras = extraMapper.selectList(Wrappers.lambdaQuery(HolidaysOrderExtra.class)
            .eq(HolidaysOrderExtra::getOrderId, order.getId())
            .orderByAsc(HolidaysOrderExtra::getId));
        if (!extras.isEmpty()) {
            html.append("<p><strong>Extras:</strong><br>");
            for (HolidaysOrderExtra extra : extras) {
                html.append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(extra.getTitle(), extra.getExtraType())))
                    .append(" x").append(extra.getQuantity()).append("<br>");
            }
            html.append("</p>");
        }
        // Shows what was actually collected just now, not the order total - on a deposit-plan
        // booking this event fires when only the deposit has cleared (#136).
        html.append("<p><strong>Amount paid:</strong> ").append(order.getPaidAmount()).append(' ').append(order.getCurrency())
            .append(" of ").append(order.getTotalAmount()).append(' ').append(order.getCurrency()).append("</p>");
        String adminLink = teamNotificationService.adminUrl("boxhilltravel_manager/order");
        if (StringUtils.isNotBlank(adminLink)) {
            html.append("<p><a href=\"").append(adminLink).append("\">View in admin</a></p>");
        }
        teamNotificationService.notifyTeam(subject, html.toString(), order.getContactEmail());
    }

}
