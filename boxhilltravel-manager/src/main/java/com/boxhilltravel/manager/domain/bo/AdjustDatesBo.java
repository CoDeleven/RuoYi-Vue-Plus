package com.boxhilltravel.manager.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Staff request to arrive earlier or depart later on the same booking (#137 item 6) - not a
 * change of departure/tour, so no seat or price impact. Either field may be omitted.
 */
@Data
public class AdjustDatesBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private LocalDate departureDate;

    private LocalDate returnDate;

}
