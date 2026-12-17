package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Staff change to an order's single-room count (#137 item 5): share &lt;-&gt; own room, or add/
 * remove single rooms. The supplement difference is charged or refunded, no change fee.
 */
@Data
public class RoomArrangementBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "Single room count is required")
    @Min(value = 0, message = "Single rooms cannot be negative")
    private Integer singleRooms;

}
