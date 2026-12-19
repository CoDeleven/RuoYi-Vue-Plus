package com.boxhilltravel.manager.service.impl;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.constant.DestinationPlaceType;
import com.boxhilltravel.core.domain.HolidaysDestination;
import com.boxhilltravel.core.domain.HolidaysDestinationPageContent;
import com.boxhilltravel.core.domain.HolidaysDestinationTagRel;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.domain.HolidaysTourItinerary;
import com.boxhilltravel.core.domain.bo.HolidaysDestinationBo;
import com.boxhilltravel.core.domain.vo.HolidaysDestinationVo;
import com.boxhilltravel.core.mapper.HolidaysDestinationMapper;
import com.boxhilltravel.core.mapper.HolidaysDestinationPageContentMapper;
import com.boxhilltravel.core.mapper.HolidaysDestinationTagRelMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.util.PublicApiCache;
import com.boxhilltravel.manager.service.IHolidaysDestinationService;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 目的地分类Service业务层处理
 *
 * @author Lion Li
 * @date 2026-06-27 16:41:24
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class HolidaysDestinationServiceImpl implements IHolidaysDestinationService {

    private static final long LEVEL_PLACE = 3L;
    private static final int MAX_LISTED_TOURS = 5;

    private final HolidaysDestinationMapper holidaysDestinationMapper;
    private final HolidaysTourItineraryMapper tourItineraryMapper;
    private final HolidaysTourMapper tourMapper;
    private final HolidaysDestinationPageContentMapper pageContentMapper;
    private final HolidaysDestinationTagRelMapper destinationTagRelMapper;

/**
     * 查询目的地分类
     *
     * @param id 主键
     * @return 目的地分类
     */
    @Override
    public HolidaysDestinationVo queryById(Long id) {
        return holidaysDestinationMapper.selectVoById(id);
    }

    /**
     * 分页查询目的地分类列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 目的地分类分页列表
     */
    @Override
    public PageResult<HolidaysDestinationVo> queryPageList(HolidaysDestinationBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<HolidaysDestination> lqw = buildQueryWrapper(bo);
        Page<HolidaysDestinationVo> result = holidaysDestinationMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    /**
     * 查询符合条件的目的地分类列表
     *
     * @param bo 查询条件
     * @return 目的地分类列表
     */
    @Override
    public List<HolidaysDestinationVo> queryList(HolidaysDestinationBo bo) {
        LambdaQueryWrapper<HolidaysDestination> lqw = buildQueryWrapper(bo);
        return holidaysDestinationMapper.selectVoList(lqw);
    }


    private LambdaQueryWrapper<HolidaysDestination> buildQueryWrapper(HolidaysDestinationBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<HolidaysDestination> lqw = QueryBuilder.lambda(HolidaysDestination.class)
            .likeIfText(HolidaysDestination::getName, bo.getName())
            .eqIfPresent(HolidaysDestination::getParentId, bo.getParentId())
            .eqIfPresent(HolidaysDestination::getLevel, bo.getLevel())
            .eqIfText(HolidaysDestination::getPlaceType, bo.getPlaceType())
            .eqIfPresent(HolidaysDestination::getAdminParentId, bo.getAdminParentId())
            .eqIfText(HolidaysDestination::getImage, bo.getImage())
            .eqIfText(HolidaysDestination::getDescription, bo.getDescription())
            .eqIfPresent(HolidaysDestination::getSort, bo.getSort())
            .eqIfPresent(HolidaysDestination::getStatus, bo.getStatus())
            .betweenParams(HolidaysDestination::getDeletedAt, params, "beginDeletedAt", "endDeletedAt")
            .orderByAsc(HolidaysDestination::getId)
            .build();
        // English name search: part of the name, upper/lower case and accents ignored.
        // English names are plain A-Z, so "Hà Nội", "ha noi" and "Hanoi" all find "Hanoi";
        // the local name is searched too, so "Huế" or "西安" also work.
        String keyword = StringUtils.trim(bo.getNameEn());
        if (StringUtils.isNotBlank(keyword)) {
            String plain = toPlainAscii(keyword);
            String compact = plain.replace(" ", "").replace("'", "");
            lqw.and(w -> {
                w.like(HolidaysDestination::getNameEn, plain)
                    .or().like(HolidaysDestination::getName, keyword);
                if (!compact.isEmpty()) {
                    // "Ha Noi" also finds "Hanoi", and "xian" finds "Xi'an"
                    w.or().apply("REPLACE(REPLACE(name_en, ' ', ''), '''', '') LIKE {0}", "%" + compact + "%");
                }
            });
        }
        return lqw;
    }

    /**
     * Strips accents and maps letters that have no accent-free decomposition (Đ, Ł, ı, ß, Ø...),
     * so a search typed with or without accents matches the plain English name.
     */
    static String toPlainAscii(String value) {
        if (value == null) {
            return "";
        }
        String mapped = value
            .replace("Đ", "D").replace("đ", "d")
            .replace("Ł", "L").replace("ł", "l")
            .replace("ı", "i").replace("İ", "I")
            .replace("Ø", "O").replace("ø", "o")
            .replace("Æ", "AE").replace("æ", "ae")
            .replace("Œ", "OE").replace("œ", "oe")
            .replace("ß", "ss").replace("Þ", "Th").replace("þ", "th")
            .replace("Ħ", "H").replace("ħ", "h");
        String decomposed = Normalizer.normalize(mapped, Normalizer.Form.NFKD);
        return decomposed.replaceAll("\\p{M}+", "").trim();
    }

    /**
     * 新增目的地分类
     *
     * @param bo 目的地分类
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(HolidaysDestinationBo bo) {
        HolidaysDestination add = MapstructUtils.convert(bo, HolidaysDestination.class);
        validEntityBeforeSave(add);
        boolean flag = holidaysDestinationMapper.insert(add) > 0;
        if (flag) {
            bo.setId(add.getId());
            evictPublicDestinationCaches();
        }
        return flag;
    }

    /**
     * 修改目的地分类
     *
     * @param bo 目的地分类
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(HolidaysDestinationBo bo) {
        HolidaysDestination update = MapstructUtils.convert(bo, HolidaysDestination.class);
        // An update skips null fields, so the admin clears "In province" with 0 and Type with ""
        boolean clearAdminParent = bo.getAdminParentId() != null && bo.getAdminParentId() <= 0;
        boolean clearPlaceType = bo.getPlaceType() != null && StringUtils.isBlank(bo.getPlaceType());
        validEntityBeforeSave(update);
        boolean updated = holidaysDestinationMapper.updateById(update) > 0;
        if (updated && (clearAdminParent || clearPlaceType)) {
            LambdaUpdateWrapper<HolidaysDestination> clear = Wrappers.lambdaUpdate(HolidaysDestination.class)
                .eq(HolidaysDestination::getId, update.getId());
            if (clearAdminParent) {
                clear.set(HolidaysDestination::getAdminParentId, null);
            }
            if (clearPlaceType) {
                clear.set(HolidaysDestination::getPlaceType, null);
            }
            holidaysDestinationMapper.update(null, clear);
        }
        if (updated) {
            evictPublicDestinationCaches();
        }
        return updated;
    }



    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(HolidaysDestination entity) {
        if (entity.getPlaceType() != null && StringUtils.isBlank(entity.getPlaceType())) {
            entity.setPlaceType(null);
        }
        if (StringUtils.isNotBlank(entity.getPlaceType())) {
            String canonical = DestinationPlaceType.canonical(entity.getPlaceType());
            if (canonical == null) {
                throw new ServiceException("Unknown place type \"" + entity.getPlaceType()
                    + "\". Use one of: " + String.join(", ", DestinationPlaceType.ALL));
            }
            entity.setPlaceType(canonical);
        }
        Long adminParentId = entity.getAdminParentId();
        if (adminParentId != null && adminParentId <= 0) {
            entity.setAdminParentId(null);
            adminParentId = null;
        }
        if (adminParentId != null) {
            if (Objects.equals(adminParentId, entity.getId())) {
                throw new ServiceException("A place cannot be \"in province\" of itself.");
            }
            HolidaysDestination province = holidaysDestinationMapper.selectById(adminParentId);
            if (province == null || province.getDeletedAt() != null
                || !Objects.equals(province.getLevel(), LEVEL_PLACE)) {
                throw new ServiceException("The \"In province\" choice must be a province, state or region of the same country.");
            }
            Long parentId = entity.getParentId();
            if (parentId == null && entity.getId() != null) {
                HolidaysDestination current = holidaysDestinationMapper.selectById(entity.getId());
                parentId = current == null ? null : current.getParentId();
            }
            if (!Objects.equals(province.getParentId(), parentId)) {
                throw new ServiceException("The \"In province\" choice must be in the same country as the place.");
            }
            if (province.getAdminParentId() != null) {
                throw new ServiceException("\"" + displayName(province) + "\" is itself inside another province, so it cannot be used as \"In province\".");
            }
        }
        if (StringUtils.isNotBlank(entity.getSlug())) {
            entity.setSlug(entity.getSlug().trim().toLowerCase());
            if (!entity.getSlug().matches("[a-z0-9]+(-[a-z0-9]+)*")) {
                throw new ServiceException("A web address part may only use a-z, 0-9 and single hyphens.");
            }
        }
    }


    /**
     * 校验并批量删除目的地分类信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            checkNotInUse(ids);
        }
        boolean flag = holidaysDestinationMapper.deleteByIds(ids) > 0;
        if (flag) {
            evictPublicDestinationCaches();
        }
        return flag;
    }

    /** A destination add/edit/delete can change tour_counts and the available destination tree (#194). */
    private void evictPublicDestinationCaches() {
        PublicApiCache.evict(PublicApiCache.DESTINATION_TOUR_COUNTS);
        PublicApiCache.evict(PublicApiCache.DESTINATION_AVAILABLE_TREE);
    }

    /**
     * Refuses to delete a destination that something still points at. A real delete would leave
     * itinerary days, page content, tags or child places pointing at nothing (the tour then drops
     * out of the country filter and the "N tours" counts). Hiding the destination is the safe way.
     */
    private void checkNotInUse(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        List<String> problems = new ArrayList<>();
        for (Long id : ids) {
            HolidaysDestination destination = holidaysDestinationMapper.selectById(id);
            if (destination == null) {
                continue;
            }
            List<String> uses = describeUses(id);
            if (!uses.isEmpty()) {
                problems.add("\"" + displayName(destination) + "\" is still used by " + String.join("; ", uses));
            }
        }
        if (!problems.isEmpty()) {
            throw new ServiceException("Cannot delete: " + String.join(". ", problems)
                + ". Set it to Hidden instead, or move those items to another destination first.");
        }
    }

    private List<String> describeUses(Long id) {
        List<String> uses = new ArrayList<>();
        Integer itineraryId = id.intValue();
        List<HolidaysTourItinerary> days = tourItineraryMapper.selectList(Wrappers.lambdaQuery(HolidaysTourItinerary.class)
            .select(HolidaysTourItinerary::getTourId)
            .and(w -> w.eq(HolidaysTourItinerary::getFromDestinationId, itineraryId)
                .or().eq(HolidaysTourItinerary::getToDestinationId, itineraryId)));
        if (!days.isEmpty()) {
            Set<Long> tourIds = days.stream().map(HolidaysTourItinerary::getTourId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
            List<String> codes = tourIds.isEmpty() ? List.of() : tourMapper.selectList(Wrappers.lambdaQuery(HolidaysTour.class)
                    .select(HolidaysTour::getId, HolidaysTour::getCode)
                    .in(HolidaysTour::getId, tourIds))
                .stream().map(t -> StringUtils.isNotBlank(t.getCode()) ? t.getCode() : "#" + t.getId()).sorted().toList();
            String listed = codes.size() > MAX_LISTED_TOURS
                ? String.join(", ", codes.subList(0, MAX_LISTED_TOURS)) + " and " + (codes.size() - MAX_LISTED_TOURS) + " more"
                : String.join(", ", codes);
            uses.add(days.size() + " itinerary day(s) in " + tourIds.size() + " tour(s)" + (listed.isEmpty() ? "" : " (" + listed + ")"));
        }
        Long pageContent = pageContentMapper.selectCount(Wrappers.lambdaQuery(HolidaysDestinationPageContent.class)
            .eq(HolidaysDestinationPageContent::getDestinationId, id));
        if (pageContent > 0) {
            uses.add("its country page content");
        }
        Long tags = destinationTagRelMapper.selectCount(Wrappers.lambdaQuery(HolidaysDestinationTagRel.class)
            .eq(HolidaysDestinationTagRel::getDestinationId, id));
        if (tags > 0) {
            uses.add(tags + " Popular/Featured list entr" + (tags == 1 ? "y" : "ies"));
        }
        Long children = holidaysDestinationMapper.selectCount(Wrappers.lambdaQuery(HolidaysDestination.class)
            .eq(HolidaysDestination::getParentId, id)
            .isNull(HolidaysDestination::getDeletedAt));
        if (children > 0) {
            uses.add(children + " place(s) inside it");
        }
        Long inProvince = holidaysDestinationMapper.selectCount(Wrappers.lambdaQuery(HolidaysDestination.class)
            .eq(HolidaysDestination::getAdminParentId, id)
            .isNull(HolidaysDestination::getDeletedAt));
        if (inProvince > 0) {
            uses.add(inProvince + " cit" + (inProvince == 1 ? "y or area that has" : "ies or areas that have") + " it as \"In province\"");
        }
        return uses;
    }

    private static String displayName(HolidaysDestination destination) {
        return StringUtils.isNotBlank(destination.getNameEn()) ? destination.getNameEn() : destination.getName();
    }

    @Override
    public List<HolidaysDestinationVo> queryByIds(String ids) {
        List<String> split = StrUtil.split(ids, ",");
        return holidaysDestinationMapper.selectVoByIds(split);
    }
}


