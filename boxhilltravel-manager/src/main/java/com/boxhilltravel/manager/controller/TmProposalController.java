package com.boxhilltravel.manager.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.boxhilltravel.manager.domain.bo.CopyFromTourBo;
import com.boxhilltravel.manager.domain.bo.CreateProposalBo;
import com.boxhilltravel.manager.domain.bo.ExtendProposalBo;
import com.boxhilltravel.manager.domain.bo.SendProposalBo;
import com.boxhilltravel.manager.domain.bo.StaffConvertProposalBo;
import com.boxhilltravel.manager.domain.bo.TmProposalDaysBo;
import com.boxhilltravel.manager.domain.bo.TmProposalVersionHeaderBo;
import com.boxhilltravel.manager.domain.bo.WithdrawProposalBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.domain.vo.TmProposalVersionDetailVo;
import com.boxhilltravel.manager.domain.vo.TmProposalWithVersionsVo;
import com.boxhilltravel.manager.service.ITmProposalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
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
 * Admin tailor-made proposal editor (#142 Step 2): day-by-day itinerary, pricing/terms, send,
 * extend, withdraw, and the staff-side "customer accepted by phone/WhatsApp" convert-to-order.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/boxhilltravel_manager/tm-proposal")
public class TmProposalController extends BaseController {

    private final ITmProposalService proposalService;

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:add")
    @Log(title = "Tailor-made proposal", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Long> create(@Valid @RequestBody CreateProposalBo bo) {
        return R.ok(proposalService.create(bo));
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:query")
    @GetMapping("/by-enquiry/{enquiryId}")
    public R<List<TmProposalWithVersionsVo>> byEnquiry(@NotNull(message = "Enquiry id is required") @PathVariable Long enquiryId) {
        return R.ok(proposalService.listByEnquiry(enquiryId));
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:query")
    @GetMapping("/versions/{versionId}")
    public R<TmProposalVersionDetailVo> versionDetail(@NotNull(message = "Version id is required") @PathVariable Long versionId) {
        return R.ok(proposalService.getVersionDetail(versionId));
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:query")
    @GetMapping("/versions/{versionId}/preview")
    public R<TmProposalVersionDetailVo> preview(@NotNull(message = "Version id is required") @PathVariable Long versionId) {
        return R.ok(proposalService.getVersionDetail(versionId));
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:edit")
    @Log(title = "Tailor-made proposal version", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/versions/{versionId}")
    public R<Void> updateHeader(@NotNull(message = "Version id is required") @PathVariable Long versionId,
                                 @Valid @RequestBody TmProposalVersionHeaderBo bo) {
        proposalService.updateVersionHeader(versionId, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:edit")
    @Log(title = "Tailor-made proposal days", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/versions/{versionId}/days")
    public R<Void> replaceDays(@NotNull(message = "Version id is required") @PathVariable Long versionId,
                                @Valid @RequestBody TmProposalDaysBo bo) {
        proposalService.replaceDays(versionId, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:edit")
    @Log(title = "Tailor-made proposal copy from tour", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/versions/{versionId}/copy-from-tour")
    public R<Void> copyFromTour(@NotNull(message = "Version id is required") @PathVariable Long versionId,
                                 @Valid @RequestBody CopyFromTourBo bo) {
        proposalService.copyFromTour(versionId, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:edit")
    @Log(title = "Tailor-made proposal new version", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{proposalId}/versions")
    public R<Long> createNewVersion(@NotNull(message = "Proposal id is required") @PathVariable Long proposalId) {
        return R.ok(proposalService.createNewVersion(proposalId));
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:send")
    @Log(title = "Tailor-made proposal send", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/versions/{versionId}/send")
    public R<Void> send(@NotNull(message = "Version id is required") @PathVariable Long versionId,
                         @RequestBody SendProposalBo bo) {
        proposalService.send(versionId, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:send")
    @Log(title = "Tailor-made proposal extend", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/versions/{versionId}/extend")
    public R<Void> extend(@NotNull(message = "Version id is required") @PathVariable Long versionId,
                           @Valid @RequestBody ExtendProposalBo bo) {
        proposalService.extend(versionId, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:edit")
    @Log(title = "Tailor-made proposal withdraw", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{proposalId}/withdraw")
    public R<Void> withdraw(@NotNull(message = "Proposal id is required") @PathVariable Long proposalId,
                             @Valid @RequestBody WithdrawProposalBo bo) {
        proposalService.withdraw(proposalId, bo);
        return R.ok();
    }

    @SaCheckPermission("boxhilltravel_manager:tm_proposal:convert")
    @Log(title = "Tailor-made proposal convert to order", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/versions/{versionId}/convert-to-order")
    public R<ConvertToOrderResultVo> convertToOrder(@NotNull(message = "Version id is required") @PathVariable Long versionId,
                                                     @Valid @RequestBody StaffConvertProposalBo bo) {
        return R.ok(proposalService.convertToOrder(versionId, bo));
    }

}
