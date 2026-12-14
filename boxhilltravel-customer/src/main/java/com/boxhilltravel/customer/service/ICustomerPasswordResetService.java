package com.boxhilltravel.customer.service;

import com.boxhilltravel.customer.domain.bo.ConfirmPasswordResetBo;
import com.boxhilltravel.customer.domain.bo.RequestPasswordResetBo;

public interface ICustomerPasswordResetService {

    /**
     * Emails a reset link when the address belongs to an account. Always succeeds from the
     * caller's point of view, so a stranger can't use this to find out which emails are registered.
     */
    void requestReset(RequestPasswordResetBo bo);

    void confirmReset(ConfirmPasswordResetBo bo);

}
