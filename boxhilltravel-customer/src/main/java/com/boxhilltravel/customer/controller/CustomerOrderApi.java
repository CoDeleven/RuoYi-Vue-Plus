package com.boxhilltravel.customer.controller;

import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.customer.domain.bo.CreateOrderBo;
import com.boxhilltravel.customer.domain.bo.CustomerTravelerPassportBo;
import com.boxhilltravel.customer.domain.vo.HolidaysOrderReceiptVo;
import com.boxhilltravel.customer.domain.vo.OrderListItemVo;
import com.boxhilltravel.customer.service.ICustomerOrderService;
import com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo;
import com.boxhilltravel.payment.domain.vo.PaymentStatusVo;
import com.boxhilltravel.payment.service.StripePaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.web.core.BaseController;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.common.redis.annotation.RateLimiter;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.redis.enums.LimitType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Customer order API.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/orders")
public class CustomerOrderApi extends BaseController {

    private final ICustomerOrderService customerOrderService;
    private final StripePaymentService stripePaymentService;

    @RepeatSubmit(interval = 5000, message = "Your booking is already being created. Please wait a moment.")
    @RateLimiter(time = 600, count = 10, limitType = LimitType.IP)
    @PostMapping
    public R<HolidaysOrderVo> create(@Valid @RequestBody CreateOrderBo bo) {
        return R.ok(customerOrderService.create(bo));
    }

    @GetMapping("/{id}")
    public R<HolidaysOrderVo> detail(@NotNull(message = "Order id is required") @PathVariable Long id) {
        return R.ok(customerOrderService.queryById(id));
    }

    @RepeatSubmit
    @PutMapping("/{id}/travelers/{travelerId}/passport")
    public R<Void> updateTravelerPassport(@NotNull(message = "Order id is required") @PathVariable Long id,
                                           @NotNull @PathVariable Long travelerId,
                                           @Valid @RequestBody CustomerTravelerPassportBo bo) {
        return toAjax(customerOrderService.updateTravelerPassport(id, travelerId, bo));
    }

    @RepeatSubmit
    @PostMapping("/{id}/confirm-travelers")
    public R<Void> confirmTravelerDetails(@NotNull(message = "Order id is required") @PathVariable Long id) {
        return toAjax(customerOrderService.confirmTravelerDetails(id));
    }

    @PostMapping("/{id}/pay")
    public R<PaymentCheckoutVo> pay(@NotNull(message = "Order id is required") @PathVariable Long id) {
        return R.ok(customerOrderService.pay(id));
    }

    @GetMapping("/{id}/payment-status")
    public R<PaymentStatusVo> paymentStatus(@NotNull(message = "Order id is required") @PathVariable Long id) {
        return R.ok(stripePaymentService.queryPaymentStatus(id, LoginHelper.getUserId()));
    }

    @GetMapping("/my")
    public R<PageResult<OrderListItemVo>> my(PageQuery pageQuery, @RequestParam(required = false) Integer status) {
        return R.ok(customerOrderService.queryMyOrders(pageQuery, status));
    }

    @GetMapping("/{id}/documents")
    public R<List<HolidaysOrderDocumentVo>> documents(@NotNull(message = "Order id is required") @PathVariable Long id) {
        return R.ok(customerOrderService.listDocuments(id));
    }

    @GetMapping("/{id}/receipt")
    public R<HolidaysOrderReceiptVo> receipt(@NotNull(message = "Order id is required") @PathVariable Long id) {
        return R.ok(customerOrderService.receipt(id));
    }

}
