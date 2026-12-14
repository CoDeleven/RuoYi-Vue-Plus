package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * To-do counts on the admin home page.
 */
@Data
public class DashboardTodosVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private long paidAwaitingConfirmation;

    private long departingSoon30;

    private long passportsIncomplete;

    private long passportsIncompleteDeparting60;

    /** Null until deposits (#136) ship: the page hides the card while this is null. */
    private Long balanceDue;

    private Long balanceOverdue;

    private long unreadEnquiries;

    private long pendingReviews;

}
