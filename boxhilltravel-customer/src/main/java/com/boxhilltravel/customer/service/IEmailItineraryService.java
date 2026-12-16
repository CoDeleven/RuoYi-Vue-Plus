package com.boxhilltravel.customer.service;

import com.boxhilltravel.customer.domain.bo.EmailItineraryBo;

/**
 * "Email me this itinerary" service.
 */
public interface IEmailItineraryService {

    /**
     * Email a tour's itinerary link to the customer, and record the request as a contact-us lead.
     *
     * @param code       tour code
     * @param bo         request details
     * @param ipAddress  client ip address
     */
    void send(String code, EmailItineraryBo bo, String ipAddress);

}
