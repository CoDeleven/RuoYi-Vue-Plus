package com.boxhilltravel.customer.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** {@code POST /api/v1/tailor-made/proposals/{proposalNo}/request-changes} (#142 Step 2.4). */
@Data
public class RequestProposalChangesBo {

    @NotNull(message = "Version number is required")
    private Integer versionNo;

    @NotBlank(message = "Message is required")
    @Size(max = 2000, message = "Message cannot exceed 2000 characters")
    private String message;

}
