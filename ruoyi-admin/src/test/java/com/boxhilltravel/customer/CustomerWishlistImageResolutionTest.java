package com.boxhilltravel.customer;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.domain.HolidaysTourItinerary;
import com.boxhilltravel.core.domain.HolidaysTourTagRel;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourTagRelMapper;
import com.boxhilltravel.customer.domain.vo.TourListItemVo;
import com.boxhilltravel.customer.service.impl.CustomerWishlistServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.system.api.OssService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** #235: the wishlist showed placeholder pictures because raw OSS ids were returned instead of resolved urls. */
@Tag("dev")
class CustomerWishlistImageResolutionTest {

    private final OssService ossService = mock(OssService.class);
    private CustomerWishlistServiceImpl service;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "test");
        TableInfoHelper.initTableInfo(assistant, HolidaysTour.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysDeparture.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysTourItinerary.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysTourTagRel.class);

        service = new CustomerWishlistServiceImpl(
            null, null, mock(HolidaysTourItineraryMapper.class), null, mock(HolidaysTourTagRelMapper.class),
            mock(HolidaysDepartureMapper.class), ossService);
    }

    @Test
    void resolvesCoverMapAndGalleryImagesToPublicUrls() {
        when(ossService.selectPublicUrlByIds(eq("111"))).thenReturn("https://cdn.example.com/cover.jpg");
        when(ossService.selectPublicUrlByIds(eq("222"))).thenReturn("https://cdn.example.com/map.jpg");
        when(ossService.selectPublicUrlByIds(eq("333,444"))).thenReturn("https://cdn.example.com/a.jpg,https://cdn.example.com/b.jpg");

        HolidaysTour tour = new HolidaysTour();
        tour.setId(1L);
        tour.setCoverImage("111");
        tour.setMapImage("222");
        tour.setImages("333,444");

        TourListItemVo vo = ReflectionTestUtils.invokeMethod(service, "toListItemVo", tour);

        assertEquals("https://cdn.example.com/cover.jpg", vo.getCoverImage());
        assertEquals("https://cdn.example.com/map.jpg", vo.getMapImage());
        assertEquals(2, vo.getImages().size());
        assertEquals("https://cdn.example.com/a.jpg", vo.getImages().get(0));
        assertEquals("https://cdn.example.com/b.jpg", vo.getImages().get(1));
    }

    @Test
    void leavesImagesNullOrEmptyWhenTourHasNone() {
        HolidaysTour tour = new HolidaysTour();
        tour.setId(2L);

        TourListItemVo vo = ReflectionTestUtils.invokeMethod(service, "toListItemVo", tour);

        assertNull(vo.getCoverImage());
        assertNull(vo.getMapImage());
        assertEquals(0, vo.getImages().size());
    }
}
