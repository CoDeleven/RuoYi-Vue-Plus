package com.boxhilltravel.core.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.constant.EnquiryPipelineStatus;
import com.boxhilltravel.core.constant.OrderType;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysEnquiryNote;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysEnquiryNoteMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #142: a paid TAILOR_MADE order's linked enquiry is marked Won exactly once, and never
 * resurrected once it has already been marked Won or Lost. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class EnquiryEventRecorderTest {

    @Mock
    private HolidaysEnquiryNoteMapper noteMapper;
    @Mock
    private CustomerContactUsMapper contactUsMapper;
    @Mock
    private HolidaysOrderMapper orderMapper;

    private EnquiryEventRecorder recorder;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), CustomerContactUs.class);
        recorder = new EnquiryEventRecorder(noteMapper, contactUsMapper, orderMapper);
    }

    @Test
    void doesNothingWhenTheOrderHasNoLinkedEnquiry() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setOrderType(OrderType.TAILOR_MADE);
        order.setEnquiryId(null);
        when(orderMapper.selectById(1L)).thenReturn(order);

        recorder.markLinkedEnquiryWon(1L);

        verify(contactUsMapper, never()).selectOne(any());
    }

    @Test
    void marksAnOpenEnquiryWon() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setOrderNo("BH-ABC123");
        order.setOrderType(OrderType.TAILOR_MADE);
        order.setEnquiryId(42L);
        when(orderMapper.selectById(1L)).thenReturn(order);

        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setPipelineStatus(EnquiryPipelineStatus.ACCEPTED.name());
        when(contactUsMapper.selectOne(any())).thenReturn(enquiry);

        recorder.markLinkedEnquiryWon(1L);

        ArgumentCaptor<LambdaUpdateWrapper<CustomerContactUs>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(contactUsMapper).update(isNull(), captor.capture());
        verify(noteMapper).insert(any(HolidaysEnquiryNote.class));
    }

    @Test
    void doesNotReopenAnAlreadyWonEnquiry() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setOrderType(OrderType.TAILOR_MADE);
        order.setEnquiryId(42L);
        when(orderMapper.selectById(1L)).thenReturn(order);

        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setPipelineStatus(EnquiryPipelineStatus.WON.name());
        when(contactUsMapper.selectOne(any())).thenReturn(enquiry);

        recorder.markLinkedEnquiryWon(1L);

        verify(contactUsMapper, never()).update(any(), any());
        verify(noteMapper, never()).insert(any(HolidaysEnquiryNote.class));
    }

    @Test
    void doesNotResurrectALostEnquiry() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setOrderType(OrderType.TAILOR_MADE);
        order.setEnquiryId(42L);
        when(orderMapper.selectById(1L)).thenReturn(order);

        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setPipelineStatus(EnquiryPipelineStatus.LOST.name());
        when(contactUsMapper.selectOne(any())).thenReturn(enquiry);

        recorder.markLinkedEnquiryWon(1L);

        verify(contactUsMapper, never()).update(any(), any());
        verify(noteMapper, never()).insert(any(HolidaysEnquiryNote.class));
    }

}
