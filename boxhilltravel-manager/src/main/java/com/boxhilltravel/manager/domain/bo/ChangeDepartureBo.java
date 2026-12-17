package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Staff request to move an order to a different departure of the same tour (#137 item 3).
 */
@Data
public class ChangeDepartureBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "New departure ID is required")
    private Long newDepartureId;

}
