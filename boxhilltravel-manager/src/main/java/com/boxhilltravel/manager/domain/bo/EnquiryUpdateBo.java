package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * {@code PUT /boxhilltravel_manager/enquiry/{id}} - editing the structured fields (#142).
 */
@Data
public class EnquiryUpdateBo {

    @Size(max = 200, message = "Destination cannot exceed 200 characters")
    private String destination;

    private Long tourId;

    @Size(max = 100, message = "Travel-when text cannot exceed 100 characters")
    private String travelWhen;

    private LocalDate startDate;

    @Min(value = 1, message = "Adults must be at least 1")
    @Max(value = 50, message = "Adults cannot exceed 50")
    private Integer adults;

    @Min(value = 0, message = "Children cannot be negative")
    @Max(value = 20, message = "Children cannot exceed 20")
    private Integer children;

    @Size(max = 50, message = "Budget cannot exceed 50 characters")
    private String budgetPerPerson;

    @Pattern(regexp = "^$|^(EMAIL|WHATSAPP)$", message = "Invalid reply channel")
    private String replyChannel;

    private LocalDate nextFollowUp;

    /** Links the enquiry to a customer account by id; null leaves it unchanged. */
    private Long customerUserId;

}
