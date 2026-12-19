package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

/**
 * A staff user, for the enquiry assignee dropdown (#142 1.4).
 */
@Data
public class StaffOptionVo {

    private Long userId;

    private String nickName;

}
