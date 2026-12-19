package com.boxhilltravel.customer.service.impl;

import cn.hutool.core.util.EscapeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.HolidaysHotDealTour;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.mapper.HolidaysHotDealTourMapper;
import com.boxhilltravel.customer.domain.bo.EmailItineraryBo;
import com.boxhilltravel.customer.domain.vo.ItineraryItemVo;
import com.boxhilltravel.customer.domain.vo.TourDetailVo;
import com.boxhilltravel.customer.service.ICustomerContactUsService;
import com.boxhilltravel.customer.service.IEmailItineraryService;
import com.boxhilltravel.customer.service.IHolidaysTourCustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * "Email me this itinerary" service implementation.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class EmailItineraryServiceImpl implements IEmailItineraryService {

    private static final String WHATSAPP_LINK = "https://wa.me/16172516434";
    private static final String CONTACT_EMAIL = "info@boxhilltravel.com";
    private static final int MAX_HIGHLIGHTS = 5;

    private final IHolidaysTourCustomerService tourCustomerService;
    private final ICustomerContactUsService contactUsService;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;
    private final HolidaysHotDealTourMapper hotDealTourMapper;

    @Override
    public void send(String code, EmailItineraryBo bo, String ipAddress) {
        TourDetailVo tour = tourCustomerService.queryDetailByCode(code);
        if (tour == null) {
            throw new ServiceException("Tour not found");
        }
        if (!Boolean.TRUE.equals(mailProperties.getEnabled())) {
            throw new ServiceException("Email service is not available");
        }
        boolean hotDeal = isHotDeal(tour.getId());
        String tourUrl = tourPageUrl(tour);
        String printUrl = StringUtils.isBlank(tourUrl) ? "" : tourUrl + "/print";
        if (StringUtils.isBlank(tourUrl)) {
            // Same root cause as #218: boxhilltravel.notify.site-url missing in this environment.
            // Rather than send a button/link pointing at href="", skip them entirely.
            log.warn("boxhilltravel.notify.site-url is not configured; the itinerary email for tour {} will be sent without the view/PDF links", tour.getCode());
        }
        String replyTo = StringUtils.blankToDefault(notifyProperties.getReplyFromEmail(), CONTACT_EMAIL);
        String messageId = MailBuilder.of()
            .to(bo.getEmailAddress())
            .replyTo(replyTo)
            .subject(buildSubject(tour))
            .html(buildHtml(tour, bo, hotDeal, tourUrl, printUrl))
            .send();
        log.info("Itinerary email sent to {} for tour {} ({}), message-id={}", bo.getEmailAddress(), tour.getCode(), tour.getName(), messageId);
        recordLead(tour, bo, ipAddress);
    }

    private boolean isHotDeal(Long tourId) {
        if (tourId == null) {
            return false;
        }
        return hotDealTourMapper.selectCount(Wrappers.lambdaQuery(HolidaysHotDealTour.class)
            .eq(HolidaysHotDealTour::getTourId, tourId)) > 0;
    }

    private String buildSubject(TourDetailVo tour) {
        String name = StringUtils.blankToDefault(tour.getName(), "BoxHillTravel tour");
        if (tour.getDurationDays() != null) {
            return "Your itinerary: " + name + " (" + tour.getDurationDays() + " days)";
        }
        return "Your itinerary: " + name;
    }

    private String buildHtml(TourDetailVo tour, EmailItineraryBo bo, boolean hotDeal, String tourUrl, String printUrl) {
        String name = EscapeUtil.escapeHtml4(StringUtils.blankToDefault(tour.getName(), "your tour"));
        String greeting = StringUtils.isNotBlank(bo.getFullName())
            ? "Hello " + EscapeUtil.escapeHtml4(bo.getFullName()) + ","
            : "Hello,";

        StringBuilder html = new StringBuilder();
        html.append("<div style=\"font-family:Arial,Helvetica,sans-serif;max-width:600px;margin:0 auto;color:#222;\">");
        html.append("<p>").append(greeting).append("</p>");
        html.append("<p>Here is the itinerary you requested:</p>");

        appendCoverImage(html, tour, name);

        html.append("<h2 style=\"margin-bottom:4px;\">").append(name).append("</h2>");
        html.append("<p style=\"margin-top:0;color:#555;\">Tour code: ").append(EscapeUtil.escapeHtml4(StringUtils.blankToDefault(tour.getCode(), "-"))).append("</p>");
        html.append("<ul style=\"padding-left:18px;\">");
        if (tour.getDurationDays() != null) {
            html.append("<li>").append(tour.getDurationDays()).append(" days</li>");
        }
        String priceLine = buildPriceLine(tour, hotDeal);
        if (priceLine != null) {
            html.append("<li>").append(priceLine).append("</li>");
        }
        if (StringUtils.isNotBlank(tour.getUpcomingDepartureDate())) {
            html.append("<li>Next departure: ").append(EscapeUtil.escapeHtml4(tour.getUpcomingDepartureDate())).append("</li>");
        }
        if (tour.getDestinations() != null && !tour.getDestinations().isEmpty()) {
            String route = tour.getDestinations().stream().map(EscapeUtil::escapeHtml4).collect(Collectors.joining(" &rarr; "));
            html.append("<li>Route: ").append(route).append("</li>");
        }
        html.append("</ul>");

        appendHighlights(html, tour);
        appendDayByDay(html, tour);

        if (StringUtils.isNotBlank(tourUrl)) {
            html.append("<p style=\"text-align:center;margin:28px 0 12px;\">")
                .append("<a href=\"").append(tourUrl).append("\" style=\"background:#0b5ed7;color:#fff;padding:12px 24px;")
                .append("border-radius:6px;text-decoration:none;font-weight:bold;display:inline-block;\">View full itinerary &amp; book</a>")
                .append("</p>");
        }
        if (StringUtils.isNotBlank(printUrl)) {
            html.append("<p style=\"text-align:center;margin:0 0 20px;\"><a href=\"").append(printUrl).append("\">Download PDF itinerary</a></p>");
        }

        html.append("<hr style=\"border:none;border-top:1px solid #ddd;margin:24px 0;\"/>");
        html.append("<p>Questions? WhatsApp us at <a href=\"").append(WHATSAPP_LINK).append("\">+1 617 251 6434</a> ")
            .append("or email <a href=\"mailto:").append(CONTACT_EMAIL).append("\">").append(CONTACT_EMAIL).append("</a>.</p>");

        html.append("<p style=\"color:#888;font-size:12px;\">BoxHillTravel LLC, Cambridge, Massachusetts.<br/>")
            .append("You asked for this itinerary on boxhilltravel.com.</p>");
        html.append("</div>");
        return html.toString();
    }

    private void appendCoverImage(StringBuilder html, TourDetailVo tour, String escapedName) {
        if (StringUtils.isBlank(tour.getCoverImage())) {
            // TourDetailVo.coverImage already comes from PublicImageUrlResolver, which only ever
            // returns a working public HTTPS url or null (see #204) - a blank value here means
            // there genuinely is no usable public image, not a resolver failure to retry.
            return;
        }
        html.append("<p><img src=\"").append(tour.getCoverImage()).append("\" alt=\"").append(escapedName)
            .append("\" style=\"width:100%;max-width:600px;border-radius:8px;\"/></p>");
    }

    private String buildPriceLine(TourDetailVo tour, boolean hotDeal) {
        if (tour.getSalePrice() == null) {
            return null;
        }
        String currency = StringUtils.blankToDefault(tour.getCurrency(), "USD");
        StringBuilder line = new StringBuilder("From ").append(currency).append(" ")
            .append(tour.getSalePrice().setScale(0, RoundingMode.HALF_UP)).append(" per person");
        if (hotDeal && tour.getBasePrice() != null && tour.getBasePrice().compareTo(BigDecimal.ZERO) > 0
            && tour.getBasePrice().compareTo(tour.getSalePrice()) > 0) {
            BigDecimal percentOff = tour.getBasePrice().subtract(tour.getSalePrice())
                .divide(tour.getBasePrice(), 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
            line.append(" (-").append(percentOff.setScale(0, RoundingMode.HALF_UP)).append("%)");
        }
        return line.toString();
    }

    private void appendHighlights(StringBuilder html, TourDetailVo tour) {
        List<String> highlights = extractHighlights(tour);
        if (highlights.isEmpty()) {
            return;
        }
        html.append("<h3>Highlights</h3><ul style=\"padding-left:18px;\">");
        for (String highlight : highlights) {
            html.append("<li>").append(EscapeUtil.escapeHtml4(highlight)).append("</li>");
        }
        html.append("</ul>");
    }

    private List<String> extractHighlights(TourDetailVo tour) {
        if (tour.getItineraryList() == null) {
            return List.of();
        }
        return tour.getItineraryList().stream()
            .filter(Objects::nonNull)
            .map(ItineraryItemVo::getHighlights)
            .filter(Objects::nonNull)
            .flatMap(List::stream)
            .filter(StringUtils::isNotBlank)
            .distinct()
            .limit(MAX_HIGHLIGHTS)
            .toList();
    }

    private void appendDayByDay(StringBuilder html, TourDetailVo tour) {
        if (tour.getItineraryList() == null || tour.getItineraryList().isEmpty()) {
            return;
        }
        html.append("<h3>Day by day</h3><ul style=\"padding-left:18px;\">");
        for (ItineraryItemVo day : tour.getItineraryList()) {
            if (day.getDayNo() == null) {
                continue;
            }
            html.append("<li>Day ").append(day.getDayNo()).append(": ")
                .append(EscapeUtil.escapeHtml4(StringUtils.blankToDefault(day.getTitle(), "-"))).append("</li>");
        }
        html.append("</ul>");
    }

    private void recordLead(TourDetailVo tour, EmailItineraryBo bo, String ipAddress) {
        try {
            CustomerContactUsBo lead = new CustomerContactUsBo();
            lead.setFullName(StringUtils.blankToDefault(bo.getFullName(), "Website visitor"));
            lead.setEmailAddress(bo.getEmailAddress());
            lead.setEnquiryType("Itinerary email request");
            lead.setMessage("Requested the itinerary emailed for: " + StringUtils.blankToDefault(tour.getName(), tour.getCode()));
            contactUsService.submit(lead, ipAddress);
        } catch (Exception e) {
            log.warn("Failed to record itinerary-email lead for tour {}: {}", tour.getCode(), e.getMessage());
        }
    }

    private String tourPageUrl(TourDetailVo tour) {
        String baseUrl = StringUtils.trim(notifyProperties.getSiteUrl());
        if (StringUtils.isBlank(baseUrl)) {
            return "";
        }
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        String code = StringUtils.trim(tour.getCode());
        return baseUrl + "/tours/" + slugifyTourName(tour.getName()) + "/" + (code == null ? "" : code.toUpperCase(Locale.ROOT));
    }

    // Mirrors holidays/app/utils/tourUrl.ts#slugifyTourName.
    private String slugifyTourName(String name) {
        String normalized = Normalizer.normalize(StringUtils.blankToDefault(name, ""), Normalizer.Form.NFKD);
        String stripped = normalized.replaceAll("\\p{M}", "");
        String lower = stripped.toLowerCase(Locale.ROOT).replace("&", " and ");
        return lower.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

}
