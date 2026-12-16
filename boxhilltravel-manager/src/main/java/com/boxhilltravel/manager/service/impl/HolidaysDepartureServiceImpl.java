package com.boxhilltravel.manager.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.bo.HolidaysDepartureBo;
import com.boxhilltravel.core.domain.vo.HolidaysDepartureVo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.manager.service.IHolidaysDepartureService;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mybatis.core.page.PageQuery;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Collection;

/**
 * 团期Service业务层处理
 *
 * @author Lion Li
 * @date 2026-06-30 14:47:38
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class HolidaysDepartureServiceImpl implements IHolidaysDepartureService {

    /** Order statuses that still hold a seat or could still be fulfilled: pending, paid,
     * confirmed, completed (#152 B4). */
    private static final List<Integer> ACTIVE_ORDER_STATUSES = List.of(0, 1, 2, 3);

    private final HolidaysDepartureMapper holidaysDepartureMapper;
    private final HolidaysOrderMapper holidaysOrderMapper;

/**
     * 查询团期
     *
     * @param id 主键
     * @return 团期
     */
    @Override
    public HolidaysDepartureVo queryById(Long id) {
        HolidaysDepartureVo vo = holidaysDepartureMapper.selectVoById(id);
        if (vo == null) {
            return null;
        }
        List<HolidaysOrder> activeOrders = holidaysOrderMapper.selectList(com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getDepartureId, id)
            .in(HolidaysOrder::getStatus, ACTIVE_ORDER_STATUSES));
        vo.setActiveOrderCount((long) activeOrders.size());
        vo.setActiveTravelerCount(activeOrders.stream()
            .mapToLong(order -> order.getTravelerCount() == null ? 0L : order.getTravelerCount())
            .sum());
        return vo;
    }

    /**
     * 分页查询团期列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 团期分页列表
     */
    @Override
    public PageResult<HolidaysDepartureVo> queryPageList(HolidaysDepartureBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<HolidaysDeparture> lqw = buildQueryWrapper(bo);
        Page<HolidaysDepartureVo> result = holidaysDepartureMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    /**
     * 查询符合条件的团期列表
     *
     * @param bo 查询条件
     * @return 团期列表
     */
    @Override
    public List<HolidaysDepartureVo> queryList(HolidaysDepartureBo bo) {
        LambdaQueryWrapper<HolidaysDeparture> lqw = buildQueryWrapper(bo);
        return holidaysDepartureMapper.selectVoList(lqw);
    }


    private LambdaQueryWrapper<HolidaysDeparture> buildQueryWrapper(HolidaysDepartureBo bo) {
        return QueryBuilder.lambda(HolidaysDeparture.class)
            .eqIfPresent(HolidaysDeparture::getStatus, bo.getStatus())
            .eqIfPresent(HolidaysDeparture::getTourId, bo.getTourId())
            .geIfPresent(HolidaysDeparture::getDepartureDate, bo.getFromDate())
            .orderByAsc(HolidaysDeparture::getDepartureDate)
            .build();
    }

    /**
     * 新增团期
     *
     * @param bo 团期
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(HolidaysDepartureBo bo) {
        HolidaysDeparture add = MapstructUtils.convert(bo, HolidaysDeparture.class);
        add.setBookedCount(0L);
        add.setAvailableCount(add.getMaxCapacity());
        computeDurationDays(add);
        validEntityBeforeSave(add);
        boolean flag = holidaysDepartureMapper.insert(add) > 0;
        if (flag) {
            bo.setId(add.getId());
        }
        return flag;
    }

    /**
     * 修改团期
     *
     * @param bo 团期
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(HolidaysDepartureBo bo) {
        HolidaysDeparture update = MapstructUtils.convert(bo, HolidaysDeparture.class);
        update.setBookedCount(null);
        HolidaysDeparture existing = holidaysDepartureMapper.selectById(bo.getId());
        if (existing != null && bo.getMaxCapacity() != null) {
            long bookedCount = existing.getBookedCount() == null ? 0L : existing.getBookedCount();
            update.setAvailableCount(Math.max(0L, bo.getMaxCapacity() - bookedCount));
        } else {
            update.setAvailableCount(null);
        }
        computeDurationDays(update);
        validEntityBeforeSave(update);
        return holidaysDepartureMapper.updateById(update) > 0;
    }

    /**
     * Recomputes durationDays from departureDate/returnDate rather than trusting the client value
     * (#152 B4). Uses the inclusive day count (e.g. Mon-Wed is 3 days), one more than
     * {@code ChronoUnit.DAYS.between}, matching how trip length is normally described to travellers.
     */
    private void computeDurationDays(HolidaysDeparture entity) {
        if (entity.getDepartureDate() == null || entity.getReturnDate() == null) {
            return;
        }
        entity.setDurationDays(ChronoUnit.DAYS.between(entity.getDepartureDate(), entity.getReturnDate()) + 1);
    }

    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(HolidaysDeparture entity) {
        if (entity.getDepartureDate() != null && entity.getReturnDate() != null
            && entity.getReturnDate().isBefore(entity.getDepartureDate())) {
            throw new ServiceException("Return date must not be before the departure date");
        }
        if (entity.getMaxCapacity() != null && entity.getMaxCapacity() < 1) {
            throw new ServiceException("Capacity must be at least 1");
        }
        if (entity.getMinCapacity() != null) {
            if (entity.getMinCapacity() < 0) {
                throw new ServiceException("Minimum group size cannot be negative");
            }
            if (entity.getMaxCapacity() != null && entity.getMinCapacity() > entity.getMaxCapacity()) {
                throw new ServiceException("Minimum group size cannot exceed capacity");
            }
        }
        if (entity.getBasePrice() != null && entity.getBasePrice().signum() < 0) {
            throw new ServiceException("Price cannot be negative");
        }
        if (entity.getSalePrice() != null) {
            if (entity.getSalePrice().signum() < 0) {
                throw new ServiceException("Sale price cannot be negative");
            }
            if (entity.getBasePrice() != null && entity.getSalePrice().compareTo(entity.getBasePrice()) > 0) {
                // A sale price above the listed price is unusual but not necessarily wrong
                // (e.g. a temporary surcharge); warn rather than block the save.
                log.warn("Departure sale price {} is above its base price {} (departureId={})",
                    entity.getSalePrice(), entity.getBasePrice(), entity.getId());
            }
        }
    }


    /**
     * 校验并批量删除团期信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid && ids != null && !ids.isEmpty()) {
            Long blockedDepartureId = holidaysOrderMapper.selectList(com.baomidou.mybatisplus.core.toolkit.Wrappers
                    .lambdaQuery(HolidaysOrder.class)
                    .in(HolidaysOrder::getDepartureId, ids)
                    .in(HolidaysOrder::getStatus, ACTIVE_ORDER_STATUSES)
                    .select(HolidaysOrder::getDepartureId)
                    .last("limit 1"))
                .stream().map(HolidaysOrder::getDepartureId).findFirst().orElse(null);
            if (blockedDepartureId != null) {
                throw new ServiceException("This departure has bookings and cannot be deleted. Cancel it instead.");
            }
        }
        return holidaysDepartureMapper.deleteByIds(ids) > 0;
    }
}


