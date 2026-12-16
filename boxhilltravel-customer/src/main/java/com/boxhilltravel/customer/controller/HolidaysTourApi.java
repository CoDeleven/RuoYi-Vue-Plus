package com.boxhilltravel.customer.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.boxhilltravel.customer.domain.bo.EmailItineraryBo;
import com.boxhilltravel.customer.domain.bo.QueryTourBo;
import com.boxhilltravel.customer.domain.vo.FeaturedTourVo;
import com.boxhilltravel.customer.domain.vo.HotDealTourVo;
import com.boxhilltravel.customer.domain.vo.TourDetailVo;
import com.boxhilltravel.customer.domain.vo.TourListItemVo;
import com.boxhilltravel.customer.service.IEmailItineraryService;
import com.boxhilltravel.customer.service.IHolidaysTourCustomerService;
import com.boxhilltravel.customer.service.TurnstileVerifier;
import com.boxhilltravel.customer.util.PublicApiCache;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.ServletUtils;
import org.dromara.common.json.utils.JsonUtils;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.web.core.BaseController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/**
 * Customer tour API.
 */
@SaIgnore
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/tours")
public class HolidaysTourApi extends BaseController {

    private static final int FORBIDDEN = 403;

    private final IHolidaysTourCustomerService holidaysTourCustomerService;
    private final IEmailItineraryService emailItineraryService;
    private final TurnstileVerifier turnstileVerifier;

    @PostMapping("/list")
    public R<PageResult<TourListItemVo>> list(@RequestBody(required = false) QueryTourBo bo) {
        PublicApiCache.setCacheControl(120);
        String cacheKey = "tours_list:" + JsonUtils.toJsonString(bo);
        PageResult<TourListItemVo> result = PublicApiCache.get(cacheKey, Duration.ofMinutes(5),
            () -> holidaysTourCustomerService.queryPageList(bo));
        return R.ok(result);
    }

    @GetMapping("/detail/{id}")
    public R<TourDetailVo> detail(@NotNull(message = "Tour id is required") @PathVariable Long id) {
        return R.ok(holidaysTourCustomerService.queryDetail(id));
    }

    @GetMapping("/detail/code/{code}")
    public R<TourDetailVo> detailByCode(
        @NotBlank(message = "Tour code is required")
        @Size(max = 64, message = "Tour code cannot exceed 64 characters")
        @PathVariable String code) {
        return R.ok(holidaysTourCustomerService.queryDetailByCode(code));
    }

    @GetMapping("/hot")
    public R<List<HotDealTourVo>> hot(@RequestParam(required = false) Integer limit) {
        PublicApiCache.setCacheControl(120);
        List<HotDealTourVo> result = PublicApiCache.get("tours_hot:" + limit, Duration.ofMinutes(5),
            () -> holidaysTourCustomerService.queryHotTours(limit));
        return R.ok(result);
    }

    @GetMapping("/featured")
    public R<List<FeaturedTourVo>> featured(@RequestParam(required = false) Integer limit) {
        PublicApiCache.setCacheControl(120);
        List<FeaturedTourVo> result = PublicApiCache.get("tours_featured:" + limit, Duration.ofMinutes(5),
            () -> holidaysTourCustomerService.queryFeaturedTours(limit));
        return R.ok(result);
    }

    @RepeatSubmit(message = "Your request was already sent. Please wait a moment before sending it again.")
    @PostMapping("/{code}/email-itinerary")
    public R<Void> emailItinerary(
        @NotBlank(message = "Tour code is required")
        @Size(max = 64, message = "Tour code cannot exceed 64 characters")
        @PathVariable String code,
        @Validated @RequestBody EmailItineraryBo bo) {
        String clientIp = ServletUtils.getClientIP();
        if (!turnstileVerifier.verify(bo.getTurnstileToken(), clientIp)) {
            throw new ServiceException("Verification failed. Please try again.", FORBIDDEN);
        }
        emailItineraryService.send(code, bo, clientIp);
        return R.ok();
    }

}
