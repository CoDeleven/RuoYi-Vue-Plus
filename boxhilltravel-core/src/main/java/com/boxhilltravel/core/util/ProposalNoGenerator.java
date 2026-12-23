package com.boxhilltravel.core.util;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import org.dromara.common.core.exception.ServiceException;
import org.springframework.dao.DuplicateKeyException;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

/**
 * Generates and assigns {@code holidays_tm_proposal.proposal_no} (#142 Step 2), e.g.
 * {@code TM2612090001}: "TM" + today's date, same random-suffix-and-retry collision handling as
 * {@link OrderNoGenerator} rather than a daily sequence counter, which would need its own locking
 * to stay race-free under concurrent creates.
 */
public final class ProposalNoGenerator {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyMMdd");
    private static final String ALPHABET = "0123456789";
    private static final int LENGTH = 4;
    private static final int MAX_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private ProposalNoGenerator() {
    }

    /** Assigns a fresh, unique proposal number to {@code proposal} and inserts it, retrying on a
     * concurrent collision. */
    public static void insertWithUniqueNo(HolidaysTmProposalMapper proposalMapper, HolidaysTmProposal proposal) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            proposal.setProposalNo(generate(proposalMapper));
            try {
                proposalMapper.insert(proposal);
                return;
            } catch (DuplicateKeyException ignored) {
                // proposal_no collided with a concurrent insert; try again with a fresh one
            }
        }
        throw new ServiceException("Could not generate a unique proposal number. Please try again.");
    }

    private static String generate(HolidaysTmProposalMapper proposalMapper) {
        String prefix = "TM" + LocalDate.now().format(DATE_FORMAT);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = prefix + randomSuffix();
            if (proposalMapper.selectCount(Wrappers.lambdaQuery(HolidaysTmProposal.class)
                .eq(HolidaysTmProposal::getProposalNo, candidate)) == 0) {
                return candidate;
            }
        }
        throw new ServiceException("Could not generate a unique proposal number. Please try again.");
    }

    private static String randomSuffix() {
        StringBuilder suffix = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return suffix.toString();
    }

    /** A random, URL-safe token for {@code holidays_tm_proposal.access_token} (#240). */
    public static String generateAccessToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
