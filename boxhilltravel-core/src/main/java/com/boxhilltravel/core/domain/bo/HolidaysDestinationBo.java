package com.boxhilltravel.core.domain.bo;

import com.boxhilltravel.core.domain.HolidaysDestination;
import org.dromara.common.core.validate.AddGroup;
import org.dromara.common.core.validate.EditGroup;
import io.github.linpeilie.annotations.AutoMapper;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 目的地分类业务对象 holidays_destination
 *
 * @author Lion Li
 * @date 2026-06-27 16:41:24
 */
@Data
@AutoMapper(target = HolidaysDestination.class, reverseConvertGenerate = false)
public class HolidaysDestinationBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 目的地ID
     */
    @NotNull(message = "{boxhilltravel.validation.destinationId.required}", groups = { EditGroup.class })
    private Long id;

    /**
     * 目的地名称
     */
    @NotBlank(message = "{boxhilltravel.validation.destinationName.required}", groups = { AddGroup.class, EditGroup.class })
    private String name;

    /**
     * 目的地英文名称
     */
    private String nameEn;

    /**
     * 父级ID，0表示顶级（大洲）
     */
    private Long parentId;

    /**
     * 层级：1大洲 2国家 3城市
     */
    @NotNull(message = "{boxhilltravel.validation.destinationLevel.required}", groups = { AddGroup.class, EditGroup.class })
    private Long level;

    /**
     * 封面图URL
     */
    private String image;

    /**
     *
     */
    private String description;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 状态 0禁用 1启用
     */
    @NotNull(message = "{boxhilltravel.validation.status.required}", groups = { AddGroup.class, EditGroup.class })
    private Long status;

    /**
     * 地点类型（仅第3层）：Province、State、Prefecture、Region、County、Municipality、
     * Autonomous region、SAR、Governorate、City、Area 等。为空表示未分类。
     */
    private String placeType;

    /**
     * 所属行政区ID（"In province"）：城市/景区所在的第3层省、州、大区；
     * parent_id 仍指向国家。为空表示没有所属行政区（例如跨省的区域）。
     */
    private Long adminParentId;

    /**
     * 固定的网址片段（可选）。填写后不随名称修改而变化。
     */
    private String slug;

    /**
     * 删除时间
     */
    private LocalDateTime deletedAt;

    /**
     * 查询参数
     */
    private Map<String, Object> params = new HashMap<>();

}

