package com.boxhilltravel.core.util;

import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #142 Step 2: {@code TM} + today's date + a random 4-digit suffix, retried on collision. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class ProposalNoGeneratorTest {

    @Mock
    private HolidaysTmProposalMapper proposalMapper;

    @Test
    void assignsAProposalNoMatchingTheExpectedFormat() {
        when(proposalMapper.selectCount(any())).thenReturn(0L);

        HolidaysTmProposal proposal = new HolidaysTmProposal();
        ProposalNoGenerator.insertWithUniqueNo(proposalMapper, proposal);

        String expectedPrefix = "TM" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        assertTrue(proposal.getProposalNo().matches("^" + expectedPrefix + "\\d{4}$"), proposal.getProposalNo());
        verify(proposalMapper).insert(proposal);
    }

    @Test
    void retriesWithAFreshNumberOnAConcurrentInsertCollision() {
        when(proposalMapper.selectCount(any())).thenReturn(0L);
        when(proposalMapper.insert(any(HolidaysTmProposal.class))).thenThrow(new DuplicateKeyException("duplicate")).thenReturn(1);

        HolidaysTmProposal proposal = new HolidaysTmProposal();
        ProposalNoGenerator.insertWithUniqueNo(proposalMapper, proposal);

        verify(proposalMapper, times(2)).insert(proposal);
    }

}
