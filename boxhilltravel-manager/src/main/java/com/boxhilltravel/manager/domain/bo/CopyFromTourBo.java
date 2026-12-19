package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/** {@code POST /boxhilltravel_manager/tm-proposal/versions/{id}/copy-from-tour} (#142 Step 2). */
@Data
public class CopyFromTourBo {

    @NotNull(message = "Tour id is required")
    private Long tourId;

    /** Fills {@code dayDate} on each copied day when given. */
    private LocalDate startDate;

    /** true: replace the version's current days; false: append after the last existing day. */
    private boolean replace = true;

}
