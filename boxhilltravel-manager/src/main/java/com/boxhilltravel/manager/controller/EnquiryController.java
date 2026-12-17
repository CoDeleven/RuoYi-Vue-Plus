package com.boxhilltravel.manager.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.boxhilltravel.manager.domain.bo.ConvertEnquiryToOrderBo;
import com.boxhilltravel.manager.domain.bo.EnquiryAssignBo;
import com.boxhilltravel.manager.domain.bo.EnquiryBo;
import com.boxhilltravel.manager.domain.bo.EnquiryNoteBo;
import com.boxhilltravel.manager.domain.bo.EnquiryStatusBo;
import com.boxhilltravel.manager.domain.bo.EnquiryUpdateBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.domain.vo.EnquiryDetailVo;
import com.boxhilltravel.manager.domain.vo.EnquiryListVo;
import com.boxhilltravel.manager.domain.vo.EnquirySummaryVo;
import com.boxhilltravel.manager.domain.vo.StaffOptionVo;
import com.boxhilltravel.manager.service.IEnquiryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.web.core.BaseController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin tailor-made enquiry pipeline controller (#142 Step 1). Separate from
 * {@link CustomerContactUsController}, which keeps working unchanged over the same table - both
 * can read/write it until the admin is switched over to this one.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/boxhilltravel_manager/enquiry")
public class EnquiryController extends BaseController {

    private final IEnquiryService enquiryService;

    @SaCheckPermission("boxhilltravel_manager:enquiry:list")
    @GetMapping("/list")
    public R<PageResult<EnquiryListVo>> list(EnquiryBo bo, PageQuery pageQuery) {
        return R.ok(enquiryService.queryPageList(bo, pageQuery));
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:list")
    @GetMapping("/summary")
    public R<EnquirySummaryVo> summary(EnquiryBo bo) {
        return R.ok(enquiryService.querySummary(bo));
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:query")
    @GetMapping("/{id}")
    public R<EnquiryDetailVo> getInfo(@NotNull(message = "Enquiry id is required") @PathVariable Long id) {
        return R.ok(enquiryService.queryById(id));
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:edit")
    @Log(title = "Enquiry status", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@NotNull(message = "Enquiry id is required") @PathVariable Long id,
                                 @Valid @RequestBody EnquiryStatusBo bo) {
        enquiryService.updateStatus(id, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:assign")
    @Log(title = "Enquiry assign", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/assign")
    public R<Void> assign(@NotNull(message = "Enquiry id is required") @PathVariable Long id,
                           @RequestBody EnquiryAssignBo bo) {
        enquiryService.assign(id, bo.getAssigneeId());
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:assign")
    @Log(title = "Enquiry bulk assign", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/assign")
    public R<Void> bulkAssign(@RequestBody EnquiryAssignBo bo) {
        enquiryService.bulkAssign(bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:edit")
    @Log(title = "Enquiry edit", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public R<Void> update(@NotNull(message = "Enquiry id is required") @PathVariable Long id,
                           @Valid @RequestBody EnquiryUpdateBo bo) {
        enquiryService.update(id, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:edit")
    @Log(title = "Enquiry note", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/notes")
    public R<Void> addNote(@NotNull(message = "Enquiry id is required") @PathVariable Long id,
                            @Valid @RequestBody EnquiryNoteBo bo) {
        enquiryService.addNote(id, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:convert")
    @Log(title = "Enquiry convert to order", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/convert-to-order")
    public R<ConvertToOrderResultVo> convertToOrder(@NotNull(message = "Enquiry id is required") @PathVariable Long id,
                                                     @Valid @RequestBody ConvertEnquiryToOrderBo bo) {
        return R.ok(enquiryService.convertToOrder(id, bo));
    }

    @SaCheckPermission("boxhilltravel_manager:enquiry:list")
    @GetMapping("/staff-options")
    public R<List<StaffOptionVo>> staffOptions() {
        return R.ok(enquiryService.staffOptions());
    }

}
