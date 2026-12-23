package com.boxhilltravel.customer.controller;

import com.boxhilltravel.customer.domain.bo.AcceptProposalBo;
import com.boxhilltravel.customer.domain.bo.RequestProposalChangesBo;
import com.boxhilltravel.customer.domain.vo.AcceptProposalResultVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalVo;
import com.boxhilltravel.customer.service.ITailorMadeProposalService;
import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.core.utils.ServletUtils;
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

import java.util.List;

/**
 * Customer-facing tailor-made proposal API (#142 Step 2.4): "My trips", viewing a sent proposal,
 * accepting it and requesting changes. Requires a logged-in customer (no {@code @SaIgnore}) -
 * every lookup is scoped to the current user and returns 404, not 403, for anyone else's proposal.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/tailor-made")
public class TailorMadeProposalApi extends BaseController {

    private final ITailorMadeProposalService proposalService;

    @GetMapping("/proposals")
    public R<List<CustomerProposalVo>> list() {
        return R.ok(proposalService.listMine());
    }

    @GetMapping("/proposals/{proposalNo}")
    public R<CustomerProposalVo> detail(@NotBlank(message = "Proposal number is required") @PathVariable String proposalNo) {
        return R.ok(proposalService.getByProposalNo(proposalNo));
    }

    @GetMapping("/proposals/{proposalNo}/versions/{versionNo}")
    public R<CustomerProposalVo> versionDetail(@NotBlank(message = "Proposal number is required") @PathVariable String proposalNo,
                                                @NotNull(message = "Version number is required") @PathVariable Integer versionNo) {
        return R.ok(proposalService.getVersionByNo(proposalNo, versionNo));
    }

    /** Public "view without login" link (#240), put in the proposal email. Accepting still
     * requires signing in - this only shows the quote. */
    @SaIgnore
    @GetMapping("/p/{proposalNo}/{accessToken}")
    public R<CustomerProposalVo> openLink(@NotBlank(message = "Proposal number is required") @PathVariable String proposalNo,
                                           @NotBlank(message = "Access token is required") @PathVariable String accessToken,
                                           @RequestParam(required = false) Integer version) {
        return R.ok(proposalService.getByAccessToken(proposalNo, accessToken, version));
    }

    @RepeatSubmit(interval = 5000, message = "Your acceptance is already being processed. Please wait a moment.")
    @PostMapping("/proposals/{proposalNo}/accept")
    public R<AcceptProposalResultVo> accept(@NotBlank(message = "Proposal number is required") @PathVariable String proposalNo,
                                             @Valid @RequestBody AcceptProposalBo bo) {
        return R.ok(proposalService.accept(proposalNo, bo, ServletUtils.getClientIP()));
    }

    @RepeatSubmit
    @PostMapping("/proposals/{proposalNo}/request-changes")
    public R<Void> requestChanges(@NotBlank(message = "Proposal number is required") @PathVariable String proposalNo,
                                   @Valid @RequestBody RequestProposalChangesBo bo) {
        proposalService.requestChanges(proposalNo, bo);
        return R.ok();
    }

}
