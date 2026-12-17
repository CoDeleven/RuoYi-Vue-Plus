package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** {@code POST /boxhilltravel_manager/tm-proposal/versions/{id}/send} (#142 Step 2). */
@Data
public class SendProposalBo {

    private boolean sendEmail = true;

    @Size(max = 2000, message = "Message cannot exceed 2000 characters")
    private String message;

}
