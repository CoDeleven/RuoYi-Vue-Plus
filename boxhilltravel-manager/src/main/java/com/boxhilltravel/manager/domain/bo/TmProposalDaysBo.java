package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/** {@code PUT /boxhilltravel_manager/tm-proposal/versions/{id}/days}: replaces the full day list. */
@Data
public class TmProposalDaysBo {

    @NotEmpty(message = "At least one day is required")
    @Valid
    private List<TmProposalDayBo> days;

}
