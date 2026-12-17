package com.boxhilltravel.core.domain.bo;

import com.boxhilltravel.core.domain.HolidaysTour;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.dromara.common.core.validate.AddGroup;
import org.dromara.common.core.validate.EditGroup;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 线路管理业务对象 holidays_tour
 *
 * @author CoDeleven
 * @date 2026-06-26 18:26:30
 */
@Data
@AutoMapper(target = HolidaysTour.class, reverseConvertGenerate = false)
public class HolidaysTourBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 线路ID
     */
    @NotNull(message = "{boxhilltravel.validation.tourId.required}", groups = { EditGroup.class })
    private Long id;

    /**
     * 线路代码(唯一)
     */
    @NotBlank(message = "{boxhilltravel.validation.tourCode.required}", groups = { AddGroup.class, EditGroup.class })
    private String code;

    /**
     * 线路名称
     */
    @NotBlank(message = "{boxhilltravel.validation.tourName.required}", groups = { AddGroup.class, EditGroup.class })
    private String name;

    /**
     * 描述
     */
    private String description;

    /**
     * 行程天数
     */
    @NotNull(message = "{boxhilltravel.validation.durationDays.required}", groups = { AddGroup.class, EditGroup.class })
    private Integer durationDays;

    /**
     * 旅行风格
     */
    @NotNull(message = "{boxhilltravel.validation.travelStyle.required}", groups = { AddGroup.class, EditGroup.class })
    private Long travelStyle;

    /**
     * 服务等级
     */
    @NotNull(message = "{boxhilltravel.validation.serviceLevel.required}", groups = { AddGroup.class, EditGroup.class })
    private Long serviceLevel;

    /**
     * 线路强度 1-5
     */
    @NotNull(message = "{boxhilltravel.validation.physicalRating.required}", groups = { AddGroup.class, EditGroup.class })
    private Long physicalRating;

    /**
     * 线路类型
     */
    @NotNull(message = "{boxhilltravel.validation.tripType.required}", groups = { AddGroup.class, EditGroup.class })
    private Long tripType;

    /**
     * CollectionTag
     */
    private String collectionTag;

    /**
     * 国家名称关键字
     */
    private String countryName;

    /**
     * 最小年龄
     */
    private Long minAge;

    /**
     * 基础价格
     */
    @NotNull(message = "{boxhilltravel.validation.basePrice.required}", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal basePrice;

    /**
     * 销售价格
     */
    @NotNull(message = "{boxhilltravel.validation.salePrice.required}", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal salePrice;

    /**
     * Single Supplement
     */
    @DecimalMin(value = "0.00", message = "{boxhilltravel.validation.singleSupplement.min}", groups = { AddGroup.class, EditGroup.class })
    @Digits(integer = 10, fraction = 2, message = "{boxhilltravel.validation.singleSupplement.digits}", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal singleSupplement;

    /**
     * 货币
     */
    private String currency;

    /**
     * 封面图URL
     */
    private String coverImage;

    /**
     * 地图URL
     */
    private String mapImage;

    /**
     * 图册(多图，OSS id 用逗号分隔)
     */
    private String images;

    /**
     * 视频URL(YouTube/Vimeo/mp4)
     */
    private String videoUrl;

    /**
     * ????
     */
    private String notes;

    /**
     * 最晚到达时间
     */
    private String latestArrivalTime;

    /**
     * 最早离开时间
     */
    private String earliestDepartureTime;

    /**
     * 状态 0草稿 1上架 2下架
     */
    @NotNull(message = "{boxhilltravel.validation.status.required}", groups = { AddGroup.class, EditGroup.class })
    private Long status;

    /**
     * 展示排序，数值越小越靠前
     */
    @Min(value = 0, message = "排序不能小于0")
    private Integer sortOrder;

    /**
     * SEO标题
     */
    private String seoTitle;

    /**
     * SEO描述
     */
    private String seoDescription;

    /**
     * SEO关键词
     */
    private String seoKeywords;

    /**
     * 删除时间
     */
    private LocalDateTime deletedAt;

    /** Which cancellation policy's text/table this tour's page should show, and which one new
     * bookings for it are charged under; null means the current standard policy (#33). */
    private String cancellationPolicyCode;

    /** Deposit per traveller for this tour; null means the configured global default (#136). */
    private BigDecimal depositPerPerson;

    /**
     * 查询参数
     */
    private Map<String, Object> params = new HashMap<>();

}

