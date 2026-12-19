package com.boxhilltravel.manager.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import com.boxhilltravel.core.domain.bo.HolidaysOrderBo;
import com.boxhilltravel.core.domain.vo.CancellationQuoteVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderEventVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.manager.domain.bo.AddTravelerBo;
import com.boxhilltravel.manager.domain.bo.AdjustDatesBo;
import com.boxhilltravel.manager.domain.bo.ChangeDepartureBo;
import com.boxhilltravel.manager.domain.bo.OrderCancelBo;
import com.boxhilltravel.manager.domain.bo.RemoveTravelerBo;
import com.boxhilltravel.manager.domain.bo.RoomArrangementBo;
import com.boxhilltravel.manager.domain.bo.StaffTravelerEditBo;
import com.boxhilltravel.manager.domain.excel.HolidaysOrderExportVo;
import com.boxhilltravel.manager.service.IHolidaysOrderDocumentService;
import com.boxhilltravel.manager.service.IHolidaysOrderService;
import com.boxhilltravel.payment.domain.bo.RefundOrderBo;
import com.boxhilltravel.payment.domain.vo.RefundVo;
import com.boxhilltravel.payment.service.StripeRefundService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.excel.utils.ExcelBuilder;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.web.core.BaseController;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

/**
 * Order manager controller.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/boxhilltravel_manager/order")
public class HolidaysOrderController extends BaseController {

    /**
     * Defense-in-depth cap on /list page size: holding {@code boxhilltravel_manager:order:export}
     * is required to bulk-export customer PII, so a {@code :list}-only holder shouldn't be able
     * to reach the same result by paging through a very large page size.
     */
    private static final int MAX_LIST_PAGE_SIZE = 200;

    private final IHolidaysOrderService holidaysOrderService;
    private final StripeRefundService stripeRefundService;
    private final IHolidaysOrderDocumentService orderDocumentService;

    @SaCheckPermission("boxhilltravel_manager:order:list")
    @GetMapping("/list")
    public R<PageResult<HolidaysOrderVo>> list(HolidaysOrderBo bo, PageQuery pageQuery) {
        // PageQuery defaults pageSize to Integer.MAX_VALUE when it's omitted entirely, so the
        // cap must also apply to the null case, not just an explicit oversized value.
        if (pageQuery.getPageSize() == null || pageQuery.getPageSize() > MAX_LIST_PAGE_SIZE) {
            pageQuery.setPageSize(MAX_LIST_PAGE_SIZE);
        }
        return R.ok(holidaysOrderService.queryPageList(bo, pageQuery));
    }

    @SaCheckPermission("boxhilltravel_manager:order:list")
    @GetMapping("/filterConfig")
    public R<com.boxhilltravel.manager.domain.vo.OrderFilterConfigVo> filterConfig() {
        return R.ok(holidaysOrderService.getFilterConfig());
    }

    @SaCheckPermission("boxhilltravel_manager:order:export")
    @Log(title = "Order export", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HolidaysOrderBo bo, HttpServletResponse response) {
        List<HolidaysOrderExportVo> list = holidaysOrderService.queryExportList(bo);
        ExcelBuilder.of(list, HolidaysOrderExportVo.class).sheetName("Orders").toResponse(response);
    }

    @SaCheckPermission("boxhilltravel_manager:order:query")
    @GetMapping("/{id}")
    public R<HolidaysOrderVo> getInfo(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return R.ok(holidaysOrderService.queryById(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order mark completed", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/markCompleted")
    public R<Void> markCompleted(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                  @RequestParam(required = false, defaultValue = "false") boolean force) {
        return toAjax(holidaysOrderService.markCompleted(id, force));
    }

    @SaCheckPermission("boxhilltravel_manager:order:confirm")
    @Log(title = "Order confirm", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/confirm")
    public R<Void> confirm(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return toAjax(holidaysOrderService.confirm(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:confirm")
    @Log(title = "Order confirmation resend", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resendConfirmation")
    public R<Void> resendConfirmation(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return toAjax(holidaysOrderService.resendConfirmation(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:confirm")
    @Log(title = "Balance link resend", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resendBalanceLink")
    public R<Void> resendBalanceLink(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return toAjax(holidaysOrderService.resendBalanceLink(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:paylink")
    @Log(title = "Order payment link", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/payment-link")
    public R<com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo> paymentLink(
        @NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
        @RequestParam(required = false, defaultValue = "false") boolean sendEmail) {
        return R.ok(holidaysOrderService.createPaymentLink(id, sendEmail));
    }

    @SaCheckPermission("boxhilltravel_manager:order:cancel")
    @Log(title = "Order cancel", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/cancel")
    public R<Void> cancel(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                          @Valid @RequestBody OrderCancelBo bo) {
        return toAjax(holidaysOrderService.cancel(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order traveller edit", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/travelers/{travelerId}")
    public R<Void> updateTraveler(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                   @NotNull @PathVariable Long travelerId,
                                   @Valid @RequestBody StaffTravelerEditBo bo) {
        return toAjax(holidaysOrderService.updateTraveler(id, travelerId, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order traveller replace", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/travelers/{travelerId}/replace")
    public R<Void> replaceTraveler(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                    @NotNull @PathVariable Long travelerId,
                                    @Valid @RequestBody StaffTravelerEditBo bo) {
        return toAjax(holidaysOrderService.replaceTraveler(id, travelerId, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order traveller add", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/travelers")
    public R<Void> addTraveler(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                @Valid @RequestBody AddTravelerBo bo) {
        return toAjax(holidaysOrderService.addTraveler(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:refund")
    @Log(title = "Order traveller remove", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}/travelers/{travelerId}")
    public R<Void> removeTraveler(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                   @NotNull @PathVariable Long travelerId,
                                   @RequestBody(required = false) RemoveTravelerBo bo) {
        return toAjax(holidaysOrderService.removeTraveler(id, travelerId, bo == null ? new RemoveTravelerBo() : bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order departure change", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/departure")
    public R<Void> changeDeparture(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                    @Valid @RequestBody ChangeDepartureBo bo) {
        return toAjax(holidaysOrderService.changeDeparture(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order room arrangement change", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/rooms")
    public R<Void> changeRoomArrangement(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                          @Valid @RequestBody RoomArrangementBo bo) {
        return toAjax(holidaysOrderService.changeRoomArrangement(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order dates adjust", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/dates")
    public R<Void> adjustDates(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                @Valid @RequestBody AdjustDatesBo bo) {
        return toAjax(holidaysOrderService.adjustDates(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order staff remark", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/staffRemark")
    public R<Void> updateStaffRemark(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                      @Valid @RequestBody StaffRemarkBo bo) {
        return toAjax(holidaysOrderService.updateStaffRemark(id, bo.getStaffRemark()));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order traveller details unlock", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/travelers/unlock")
    public R<Void> unlockTravelerDetails(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return toAjax(holidaysOrderService.unlockTravelerDetails(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order traveller details lock", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/travelers/lock")
    public R<Void> lockTravelerDetails(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return toAjax(holidaysOrderService.lockTravelerDetails(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:query")
    @GetMapping("/{id}/events")
    public R<List<HolidaysOrderEventVo>> events(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return R.ok(holidaysOrderService.listEvents(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:refund")
    @PostMapping("/{id}/cancellationQuote")
    public R<CancellationQuoteVo> cancellationQuote(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                                     @Valid @RequestBody CancellationQuoteBo bo) {
        return R.ok(holidaysOrderService.quoteCancellation(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:refund")
    @Log(title = "Order refund", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/refund")
    public R<java.util.List<RefundVo>> refund(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                              @Valid @RequestBody RefundOrderBo bo) {
        return R.ok(stripeRefundService.refund(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:order:query")
    @GetMapping("/{id}/refunds")
    public R<List<RefundVo>> refunds(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return R.ok(stripeRefundService.list(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:query")
    @GetMapping("/{id}/documents")
    public R<List<HolidaysOrderDocumentVo>> documents(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id) {
        return R.ok(orderDocumentService.list(id));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order document upload", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<HolidaysOrderDocumentVo> uploadDocument(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                                      @RequestPart("file") MultipartFile file,
                                                      @RequestParam String label,
                                                      @RequestParam(required = false) String documentType) {
        return R.ok(orderDocumentService.upload(id, file, label, documentType));
    }

    @SaCheckPermission("boxhilltravel_manager:order:edit")
    @Log(title = "Order document delete", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}/documents/{documentId}")
    public R<Void> removeDocument(@NotNull(message = "{boxhilltravel.validation.orderId.required}") @PathVariable Long id,
                                   @NotNull @PathVariable Long documentId) {
        orderDocumentService.remove(id, documentId);
        return R.ok();
    }

    @lombok.Data
    public static class StaffRemarkBo {
        @jakarta.validation.constraints.Size(max = 2000, message = "Staff remark cannot exceed 2000 characters")
        private String staffRemark;
    }

}
