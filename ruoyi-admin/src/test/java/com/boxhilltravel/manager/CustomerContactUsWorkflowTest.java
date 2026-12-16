package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysContactUsReplyMapper;
import com.boxhilltravel.manager.service.impl.CustomerContactUsManageServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #152 B11: contact-us records can be triaged (handle status, assignee, staff note) and
 * soft-deleted rather than permanently lost. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class CustomerContactUsWorkflowTest {

    @Mock
    private CustomerContactUsMapper contactUsMapper;
    @Mock
    private HolidaysContactUsReplyMapper replyMapper;
    @Mock
    private NotifyProperties notifyProperties;
    @Mock
    private MailProperties mailProperties;

    private CustomerContactUsManageServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), CustomerContactUs.class);
        ObjectProvider<CustomerContactUsManageServiceImpl> selfProvider = mock(ObjectProvider.class);
        service = new CustomerContactUsManageServiceImpl(contactUsMapper, replyMapper, notifyProperties, mailProperties, selfProvider);
    }

    @Test
    void deleteSoftDeletesInsteadOfRemovingTheRow() {
        when(contactUsMapper.update(isNull(), any())).thenReturn(1);

        service.deleteWithValidByIds(java.util.List.of(10L), true);

        ArgumentCaptor<Wrapper<CustomerContactUs>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(contactUsMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<CustomerContactUs> update = (LambdaUpdateWrapper<CustomerContactUs>) captor.getValue();
        assertTrue(update.getParamNameValuePairs().containsValue(1));
    }

    @Test
    void handleStatusMustBeAKnownValue() {
        assertThrows(ServiceException.class, () -> service.updateHandleStatus(1L, 7));
    }

    @Test
    void handleStatusUpdateSucceedsForAValidValue() {
        when(contactUsMapper.update(isNull(), any())).thenReturn(1);

        assertEquals(true, service.updateHandleStatus(1L, 1));
    }

    @Test
    void assigningToNullUnassignsTheEnquiry() {
        when(contactUsMapper.update(isNull(), any())).thenReturn(1);

        assertEquals(true, service.assignTo(1L, null));

        ArgumentCaptor<Wrapper<CustomerContactUs>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(contactUsMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<CustomerContactUs> update = (LambdaUpdateWrapper<CustomerContactUs>) captor.getValue();
        assertTrue(update.getSqlSet().contains("assignee_id"));
    }
}
