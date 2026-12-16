package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Staff edit of a traveller's details (#134). Same field limits as the customer-facing
 * {@code CreateOrderBo.TravelerBo} (boxhilltravel-customer), which this module cannot depend on.
 */
@Data
public class StaffTravelerEditBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Boolean primaryTraveler;

    @Size(max = 20, message = "Title cannot exceed 20 characters")
    private String title;

    @NotBlank(message = "First name is required")
    @Size(max = 100, message = "First name cannot exceed 100 characters")
    private String firstName;

    @Size(max = 100, message = "Middle name cannot exceed 100 characters")
    private String middleName;

    @NotBlank(message = "Last name is required")
    @Size(max = 100, message = "Last name cannot exceed 100 characters")
    private String lastName;

    private Boolean noMiddleName;

    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Email(message = "Invalid traveler email")
    @Size(max = 100, message = "Email address cannot exceed 100 characters")
    private String email;

    @Size(max = 30, message = "Phone number cannot exceed 30 characters")
    private String phone;

    @Size(max = 100, message = "Place of birth cannot exceed 100 characters")
    private String placeOfBirth;

    @NotBlank(message = "Nationality is required")
    @Size(max = 100, message = "Nationality cannot exceed 100 characters")
    private String nationality;

    @NotBlank(message = "Passport number is required")
    @Size(max = 30, message = "Passport number cannot exceed 30 characters")
    private String passportNumber;

    @NotNull(message = "Passport expiry date is required")
    private LocalDate passportExpiryDate;

    @Size(max = 255, message = "Address cannot exceed 255 characters")
    private String address;

    @Size(max = 100, message = "City cannot exceed 100 characters")
    private String city;

    @Size(max = 100, message = "Region cannot exceed 100 characters")
    private String region;

    @Size(max = 20, message = "Postal code cannot exceed 20 characters")
    private String postalCode;

    @Size(max = 100, message = "Country cannot exceed 100 characters")
    private String country;

}
