package com.boxhilltravel.customer;

import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.mapper.HolidaysHotDealTourMapper;
import com.boxhilltravel.customer.domain.bo.EmailItineraryBo;
import com.boxhilltravel.customer.domain.vo.ItineraryItemVo;
import com.boxhilltravel.customer.domain.vo.TourDetailVo;
import com.boxhilltravel.customer.service.ICustomerContactUsService;
import com.boxhilltravel.customer.service.IHolidaysTourCustomerService;
import com.boxhilltravel.customer.service.impl.EmailItineraryServiceImpl;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #218/#219: the itinerary email must show real tour content (not just a bare link) and must
 * never send a broken href="" link, since both were found to hurt deliverability/trust. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class EmailItineraryServiceImplTest {

    @Mock
    private IHolidaysTourCustomerService tourCustomerService;
    @Mock
    private ICustomerContactUsService contactUsService;
    @Mock
    private NotifyProperties notifyProperties;
    @Mock
    private MailProperties mailProperties;
    @Mock
    private HolidaysHotDealTourMapper hotDealTourMapper;

    private EmailItineraryServiceImpl service;
    private MailBuilder builderMock;
    private MockedStatic<MailBuilder> mailBuilderStatic;

    @BeforeEach
    void setUp() {
        service = new EmailItineraryServiceImpl(tourCustomerService, contactUsService, notifyProperties, mailProperties, hotDealTourMapper);
        lenient().when(mailProperties.getEnabled()).thenReturn(true);
        lenient().when(notifyProperties.getSiteUrl()).thenReturn("https://boxhilltravel.com");
        lenient().when(notifyProperties.getReplyFromEmail()).thenReturn("info@boxhilltravel.com");

        builderMock = mock(MailBuilder.class, RETURNS_SELF);
        lenient().when(builderMock.send()).thenReturn("msg-123");
        mailBuilderStatic = mockStatic(MailBuilder.class);
        mailBuilderStatic.when(MailBuilder::of).thenReturn(builderMock);
    }

    private TourDetailVo tour() {
        TourDetailVo tour = new TourDetailVo();
        tour.setId(1L);
        tour.setCode("VN12");
        tour.setName("12-Day Vietnam Adventure");
        tour.setDurationDays(12);
        tour.setBasePrice(new BigDecimal("1000"));
        tour.setSalePrice(new BigDecimal("1000"));
        tour.setCurrency("USD");
        tour.setDestinations(List.of("Hanoi", "Halong Bay", "Ho Chi Minh City"));
        tour.setUpcomingDepartureDate("2027-01-15");
        ItineraryItemVo day1 = new ItineraryItemVo();
        day1.setDayNo(1);
        day1.setTitle("Arrival in Hanoi");
        day1.setHighlights(List.of("Old Quarter walk", "Welcome dinner"));
        ItineraryItemVo day2 = new ItineraryItemVo();
        day2.setDayNo(2);
        day2.setTitle("Halong Bay cruise");
        day2.setHighlights(List.of("Kayaking"));
        tour.setItineraryList(List.of(day1, day2));
        return tour;
    }

    private EmailItineraryBo request(String fullName) {
        EmailItineraryBo bo = new EmailItineraryBo();
        bo.setEmailAddress("customer@example.com");
        bo.setFullName(fullName);
        return bo;
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        mailBuilderStatic.close();
    }

    @Test
    void subjectIncludesTourNameAndDayCount() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).subject("Your itinerary: 12-Day Vietnam Adventure (12 days)");
        verify(builderMock).to("customer@example.com");
        verify(builderMock).replyTo("info@boxhilltravel.com");
    }

    @Test
    void greetingUsesNameWhenGiven() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request("Jane Smith"), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        assertTrue(htmlCaptor.getValue().contains("Hello Jane Smith,"));
    }

    @Test
    void greetingDefaultsToHelloWhenNameBlank() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        assertTrue(htmlCaptor.getValue().contains("<p>Hello,</p>"));
    }

    @Test
    void discountOnlyShownForARealHotDeal() {
        TourDetailVo tour = tour();
        tour.setBasePrice(new BigDecimal("1000"));
        tour.setSalePrice(new BigDecimal("800"));
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour);
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(1L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        assertTrue(htmlCaptor.getValue().contains("USD 800 per person (-20%)"));
    }

    @Test
    void discountNeverShownWhenNotAHotDeal() {
        TourDetailVo tour = tour();
        tour.setBasePrice(new BigDecimal("1000"));
        tour.setSalePrice(new BigDecimal("800"));
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour);
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        assertTrue(htmlCaptor.getValue().contains("USD 800 per person"));
        assertFalse(htmlCaptor.getValue().contains("-20%"));
    }

    @Test
    void coverImageIncludedWhenPresent() {
        TourDetailVo tour = tour();
        tour.setCoverImage("https://static.boxhilltravel.com/cover.jpg");
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour);
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        assertTrue(htmlCaptor.getValue().contains("<img src=\"https://static.boxhilltravel.com/cover.jpg\""));
    }

    @Test
    void coverImageSkippedWhenBlank() {
        TourDetailVo tour = tour();
        tour.setCoverImage(null);
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour);
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        assertFalse(htmlCaptor.getValue().contains("<img"));
    }

    @Test
    void viewAndPdfLinksPresentAndNeverBlankWhenSiteUrlConfigured() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        String html = htmlCaptor.getValue();
        assertFalse(html.contains("href=\"\""));
        assertTrue(html.contains("href=\"https://boxhilltravel.com/tours/12-day-vietnam-adventure/VN12\""));
        assertTrue(html.contains("View full itinerary"));
        assertTrue(html.contains("https://boxhilltravel.com/tours/12-day-vietnam-adventure/VN12/print\">Download PDF itinerary"));
    }

    @Test
    void linksOmittedRatherThanBlankWhenSiteUrlIsNotConfigured() {
        when(notifyProperties.getSiteUrl()).thenReturn("");
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        String html = htmlCaptor.getValue();
        assertFalse(html.contains("href=\"\""));
        assertFalse(html.contains("View full itinerary"));
        assertFalse(html.contains("Download PDF itinerary"));
    }

    @Test
    void dayByDayListedInOrderWithHighlights() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock).html(htmlCaptor.capture());
        String html = htmlCaptor.getValue();
        assertTrue(html.contains("Day 1: Arrival in Hanoi"));
        assertTrue(html.contains("Day 2: Halong Bay cruise"));
        assertTrue(html.contains("Old Quarter walk"));
        assertTrue(html.contains("Kayaking"));
    }

    @Test
    void noAttachmentsEverSent() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);

        service.send("VN12", request(null), "1.2.3.4");

        verify(builderMock, never()).files(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void leadIsRecordedOnlyAfterTheEmailSendSucceeds() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);

        service.send("VN12", request(null), "1.2.3.4");

        verify(contactUsService, times(1)).submit(org.mockito.ArgumentMatchers.any(CustomerContactUsBo.class), anyString());
    }

    @Test
    void leadIsNeverRecordedWhenTheEmailSendFails() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(hotDealTourMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        when(builderMock.send()).thenThrow(new RuntimeException("smtp down"));

        assertThrows(RuntimeException.class, () -> service.send("VN12", request(null), "1.2.3.4"));

        verify(contactUsService, never()).submit(org.mockito.ArgumentMatchers.any(), anyString());
    }

    @Test
    void mailDisabledRefusesBeforeBuildingAnything() {
        when(tourCustomerService.queryDetailByCode("VN12")).thenReturn(tour());
        when(mailProperties.getEnabled()).thenReturn(false);

        assertThrows(ServiceException.class, () -> service.send("VN12", request(null), "1.2.3.4"));

        verify(contactUsService, never()).submit(org.mockito.ArgumentMatchers.any(), anyString());
    }

    @Test
    void tourNotFoundIsRejected() {
        when(tourCustomerService.queryDetailByCode("GONE")).thenReturn(null);

        assertThrows(ServiceException.class, () -> service.send("GONE", request(null), "1.2.3.4"));
    }
}
