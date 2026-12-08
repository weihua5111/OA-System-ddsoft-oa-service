package org.flowengine.app.web.controller.ec;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcAudioRecordBo;
import org.flowengine.app.web.domain.vo.EcAudioRecordVo;
import org.flowengine.app.web.service.IEcAudioRecordService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 录音记录管理
 * <p>路径 /ec/audio-record，无统一前缀。</p>
 */
@Slf4j
@Tag(name = "录音记录管理", description = "录音：分页、详情、新增、删除")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ec/audio-record")
public class EcAudioRecordController {

    private final IEcAudioRecordService audioRecordService;

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询录音记录")
    public R<PageResult<EcAudioRecordVo>> page(EcAudioRecordBo bo) {
        int pageNum = bo.getPageNum() != null ? bo.getPageNum()
                : (bo.getPageNo() != null ? bo.getPageNo() : 1);
        int pageSize = bo.getPageSize() != null ? bo.getPageSize() : 20;

        List<EcAudioRecordVo> all = audioRecordService.listByCurrentUser();
        long total = all.size();
        int from = Math.min((pageNum - 1) * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());

        PageResult<EcAudioRecordVo> pr = new PageResult<>();
        pr.setList(all.subList(from, to));
        pr.setTotal(total);
        pr.setPageNo(pageNum);
        pr.setPageSize(pageSize);
        return R.ok(pr);
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "查询单条录音记录")
    public R<EcAudioRecordVo> get(@Parameter(description = "记录ID") @RequestParam Long id) {
        EcAudioRecordVo vo = audioRecordService.getById(id);
        return vo != null ? R.ok(vo) : R.fail("记录不存在");
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "新增录音记录")
    public R<Void> create(@Valid @RequestBody EcAudioRecordBo bo) {
        return audioRecordService.add(bo) ? R.ok("success") : R.fail("新增失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除录音记录")
    public R<Void> delete(@Parameter(description = "记录ID") @RequestParam Long id) {
        return audioRecordService.delete(id) ? R.ok("success") : R.fail("删除失败，记录不存在");
    }
}
