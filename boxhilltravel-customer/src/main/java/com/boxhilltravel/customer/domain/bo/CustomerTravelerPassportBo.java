package com.boxhilltravel.customer.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Customer self-service update of a traveller's passport details, added after booking (#55).
 * Nationality, date of birth and place of birth are optional - only applied when sent, since a
 * customer completing their passport details may not need to change those.
 */
@Data
public class CustomerTravelerPassportBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "Passport number is required")
    @Size(max = 30, message = "Passport number cannot exceed 30 characters")
    private String passportNumber;

    @NotNull(message = "Passport expiry date is required")
    private LocalDate passportExpiryDate;

    @Size(max = 100, message = "Nationality cannot exceed 100 characters")
    private String nationality;

    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Size(max = 100, message = "Place of birth cannot exceed 100 characters")
    private String placeOfBirth;

}
