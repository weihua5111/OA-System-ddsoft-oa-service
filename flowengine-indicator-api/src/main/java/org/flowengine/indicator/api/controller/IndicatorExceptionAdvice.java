package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 20261115-chenweihua
 * 指标模块异常语义（任务书 §4：业务失败必须返回非 2xx）。
 *
 * <p>为什么需要模块级 advice：全局 GlobalExceptionHandler 把 ServiceException 映射成
 * HTTP 200 + code（RuoYi 惯例），而本模块前端 DS 依赖 HTTP 状态区分「读降级 / 写报错」——
 * 200 会被当成成功。故用 basePackages 限定本模块控制器，把异常映射为真实 HTTP 状态。
 * 不改全局处理器（范围外，问题报告第 7 节留档）。</p>
 *
 * <p>20261115-chenweihua 为什么 @Order(50)（审计 M3）：全局 MybatisExceptionHandler 也是
 * @Order(100)，同级 advice 命中顺序未定义——DuplicateKey/DataAccess 异常可能被全局处理器
 * 先接走，变成 HTTP 200 + code 409/500，违反本模块「非 2xx」契约。50 先于 100 与一切无序
 * advice 命中；basePackages 限定本模块控制器，不外溢其他模块。</p>
 */
@Slf4j
@Order(50)
@RestControllerAdvice(basePackages = "org.flowengine.indicator.api.controller")
public class IndicatorExceptionAdvice {

    /** 业务异常：code 即 HTTP 状态（400/403/404/409/422/503），其余兜底 500 */
    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<R<Void>> handleServiceException(ServiceException e) {
        int code = e.getCode() != null ? e.getCode() : 500;
        int http = switch (code) {
            case 400, 403, 404, 409, 422, 503 -> code;
            default -> 500;
        };
        return ResponseEntity.status(http).body(R.fail(code, e.getMessage()));
    }

    /**
     * 20261115-chenweihua 未登录必须 401：全局 GlobalExceptionHandler#handleNotLoginException
     * 已带 @ResponseStatus(401) 真实状态码，本处理器与其同语义（401＋固定文案），
     * 保留是为了把本模块认证语义钉死在模块内，防全局处理器口径漂移；
     * 若只靠下方 RuntimeException 兜底会被吞成 500，前端 DS 无法触发静默续期/跳登录。
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<R<Void>> handleNotLoginException(NotLoginException e) {
        log.warn("[指标监测] 认证失败：{}", e.getMessage());
        return ResponseEntity.status(401).body(R.fail(401, "认证失败，无法访问系统资源"));
    }

    /**
     * 20261115-chenweihua 权限不足必须 403：全局同名处理器已带 @ResponseStatus(403)，
     * 本处理器同文案钉住模块语义（理由同 NotLogin）。
     */
    @ExceptionHandler(NotPermissionException.class)
    public ResponseEntity<R<Void>> handleNotPermissionException(NotPermissionException e) {
        log.info("[指标监测] 权限不足：{}", e.getMessage());
        return ResponseEntity.status(403).body(R.fail(403, "权限不足：" + e.getMessage()));
    }

    /**
     * 20261115-chenweihua 唯一约束冲突必须真实 409（审计 M3）：全局 MybatisExceptionHandler
     * 返回 HTTP 200 + code 409。采集并发新增同 id 由主键约束兜底（任务书 §7.2 幂等口径）——
     * Db 批量通道经 SpringCompatibleSet 的 MyBatisExceptionTranslator 翻译为 DuplicateKeyException
     * （字节码取证），B4 单行写经 SqlSessionTemplate 同翻译；前端 DS 依赖 409 判「已存在」。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<R<Void>> handleDuplicateKeyException(DuplicateKeyException e) {
        log.warn("[指标监测] 唯一约束冲突：{}", e.getMessage());
        return ResponseEntity.status(409).body(R.fail(409, "数据已存在，请勿重复提交"));
    }

    /**
     * 20261115-chenweihua 数据访问异常必须真实 500（审计 M3）：全局 MybatisExceptionHandler
     * 返回 HTTP 200 + code 500。明细只进日志不外泄（与全局 M-14 安全整改同口径）。
     * DuplicateKeyException 是其子类，由上方更具体的处理器命中。
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<R<Void>> handleDataAccessException(DataAccessException e) {
        log.error("[指标监测] 数据访问异常", e);
        return ResponseEntity.status(500).body(R.fail(500, "数据访问异常，请稍后重试"));
    }

    /**
     * 20261115-chenweihua 请求体不可读（坏 JSON/字段类型错）必须真实 400：
     * 全局 GlobalExceptionHandler 返回 HTTP 200 + code 400，采集端点推数格式错会被误判成功。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<R<Void>> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        log.warn("[指标监测] 请求参数格式错误：{}", e.getMessage());
        return ResponseEntity.status(400).body(R.fail(400, "请求参数格式错误"));
    }

    /** 20261115-chenweihua 路径/查询参数类型不匹配必须真实 400（如 pageNum 传字符串），文案口径与全局一致 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<R<Void>> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e) {
        log.warn("[指标监测] 请求参数类型不匹配：{}", e.getMessage());
        return ResponseEntity.status(400).body(R.fail(400, "请求参数类型不匹配：参数[" + e.getName() + "]"));
    }

    /**
     * 20261115-chenweihua 必填查询参数缺失必须真实 400：SSE 订阅 /api/realtime/stream 的 key
     * 是必填 @RequestParam，缺失时全局处理器回 HTTP 200 + code 400，违反模块非 2xx 契约。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<R<Void>> handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        log.warn("[指标监测] 请求参数缺失：{}", e.getMessage());
        return ResponseEntity.status(400).body(R.fail(400, "请求参数缺失：参数[" + e.getParameterName() + "]"));
    }

    /** 兜底：未预期异常一律 500，明细只进日志不外泄 */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<R<Void>> handleRuntimeException(RuntimeException e) {
        log.error("[指标监测] 系统异常", e);
        return ResponseEntity.status(500).body(R.fail(500, "系统异常，请稍后重试"));
    }
}