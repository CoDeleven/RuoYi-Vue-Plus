package com.boxhilltravel.manager;

import com.boxhilltravel.manager.controller.HolidaysDepartureController;
import com.boxhilltravel.manager.controller.HolidaysDestinationController;
import com.boxhilltravel.manager.controller.HolidaysDestinationPageContentController;
import com.boxhilltravel.manager.controller.HolidaysDestinationTagRelController;
import com.boxhilltravel.manager.controller.HolidaysFaqGroupController;
import com.boxhilltravel.manager.controller.HolidaysFaqItemController;
import com.boxhilltravel.manager.controller.HolidaysFeaturedTourController;
import com.boxhilltravel.manager.controller.HolidaysHomeBannerController;
import com.boxhilltravel.manager.controller.HolidaysHotDealTourController;
import com.boxhilltravel.manager.controller.HolidaysTourController;
import com.boxhilltravel.manager.controller.HolidaysTourItineraryActivityController;
import com.boxhilltravel.manager.controller.HolidaysTourItineraryController;
import com.boxhilltravel.manager.controller.HolidaysTourServiceItemController;
import org.dromara.common.encrypt.annotation.ApiEncrypt;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #153 Step 1 ("API encryption"): the global api-decrypt filter only touches an endpoint that
 * carries {@code @ApiEncrypt} (see CryptoFilter) -- it is opt-in per endpoint, not a global
 * request/response wrapper. None of the content-ai account's target controllers use it today,
 * so it can already call them with plain JSON; no code change was needed for that part of the
 * issue. This test only guards against that silently changing in the future, which would
 * otherwise break the content-ai account without anyone noticing.
 */
@Tag("dev")
@Tag("prod")
class ContentAiEndpointsStayUnencryptedTest {

    private static final List<Class<?>> CONTENT_AI_CONTROLLERS = List.of(
        HolidaysTourController.class,
        HolidaysTourItineraryController.class,
        HolidaysTourItineraryActivityController.class,
        HolidaysTourServiceItemController.class,
        HolidaysDepartureController.class,
        HolidaysDestinationController.class,
        HolidaysDestinationPageContentController.class,
        HolidaysDestinationTagRelController.class,
        HolidaysFeaturedTourController.class,
        HolidaysHotDealTourController.class,
        HolidaysHomeBannerController.class,
        HolidaysFaqGroupController.class,
        HolidaysFaqItemController.class
    );

    @Test
    void noContentAiControllerMethodRequiresEncryption() {
        for (Class<?> controller : CONTENT_AI_CONTROLLERS) {
            for (Method method : controller.getDeclaredMethods()) {
                assertTrue(method.getAnnotation(ApiEncrypt.class) == null,
                    controller.getSimpleName() + "#" + method.getName()
                        + " now requires @ApiEncrypt -- the content-ai service account (#153) "
                        + "cannot send the encrypted request format and will start failing on this endpoint");
            }
        }
    }

}
