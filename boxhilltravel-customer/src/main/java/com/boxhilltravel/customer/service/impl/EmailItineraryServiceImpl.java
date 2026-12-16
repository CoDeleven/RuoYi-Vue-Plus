package com.boxhilltravel.customer.service.impl;

import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.customer.domain.bo.EmailItineraryBo;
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

import java.text.Normalizer;
import java.util.Locale;

/**
 * "Email me this itinerary" service implementation.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class EmailItineraryServiceImpl implements IEmailItineraryService {

    private final IHolidaysTourCustomerService tourCustomerService;
    private final ICustomerContactUsService contactUsService;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    @Override
    public void send(String code, EmailItineraryBo bo, String ipAddress) {
        TourDetailVo tour = tourCustomerService.queryDetailByCode(code);
        if (tour == null) {
            throw new ServiceException("Tour not found");
        }
        if (!Boolean.TRUE.equals(mailProperties.getEnabled())) {
            throw new ServiceException("Email service is not available");
        }
        String link = itineraryLink(tour);
        MailBuilder.of()
            .to(bo.getEmailAddress())
            .subject("Your itinerary: " + StringUtils.blankToDefault(tour.getName(), "BoxHillTravel tour"))
            .html(buildHtml(tour, link))
            .send();
        recordLead(tour, bo, ipAddress);
    }

    private String buildHtml(TourDetailVo tour, String link) {
        StringBuilder html = new StringBuilder();
        html.append("<p>Here is the itinerary you requested:</p>");
        html.append("<p><strong>").append(StringUtils.blankToDefault(tour.getName(), "-")).append("</strong></p>");
        if (tour.getDurationDays() != null) {
            html.append("<p>Duration: ").append(tour.getDurationDays()).append(" days</p>");
        }
        if (tour.getDestinations() != null && !tour.getDestinations().isEmpty()) {
            html.append("<p>Destinations: ").append(String.join(", ", tour.getDestinations())).append("</p>");
        }
        html.append("<p><a href=\"").append(link).append("\">View the full itinerary</a></p>");
        html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
        return html.toString();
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

    private String itineraryLink(TourDetailVo tour) {
        String baseUrl = StringUtils.trim(notifyProperties.getSiteUrl());
        if (StringUtils.isBlank(baseUrl)) {
            return "";
        }
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        String code = StringUtils.trim(tour.getCode());
        return baseUrl + "/tours/" + slugifyTourName(tour.getName()) + "/" + (code == null ? "" : code.toUpperCase(Locale.ROOT)) + "#itinerary";
    }

    // Mirrors holidays/app/utils/tourUrl.ts#slugifyTourName/getTourHashPath(tour, 'itinerary').
    // The old standalone /tours/<name>/<code>/itinerary page was retired in favour of a section
    // on the tour page itself; a server redirect still covers old links, but this builds the
    // current canonical URL directly instead of relying on that redirect.
    private String slugifyTourName(String name) {
        String normalized = Normalizer.normalize(StringUtils.blankToDefault(name, ""), Normalizer.Form.NFKD);
        String stripped = normalized.replaceAll("\\p{M}", "");
        String lower = stripped.toLowerCase(Locale.ROOT).replace("&", " and ");
        return lower.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

}
