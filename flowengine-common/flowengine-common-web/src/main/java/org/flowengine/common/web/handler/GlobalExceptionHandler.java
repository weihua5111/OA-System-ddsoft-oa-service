package org.flowengine.common.web.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.http.HttpStatus;
import com.fasterxml.jackson.core.JsonParseException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.exception.base.BaseException;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.BusinessException;
import org.flowengine.common.core.exception.user.CaptchaException;
import org.flowengine.common.core.exception.user.CaptchaExpireException;
import org.flowengine.common.core.exception.user.UserException;
import org.springframework.core.annotation.Order;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.expression.ExpressionException;
import org.flowengine.common.web.utils.ClientDisconnectUtils;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.util.Locale;

/**
 * 全局异常处理器
 *
 * <p>：把「回显异常原文」与「回显固定文案」分成两类，
 * 只改后者。判据是这条 message 是不是开发者写给使用者看的：</p>
 *
 * <p>保持回显的：ServiceException / BaseException / UserException / BusinessException
 * 以及各类校验异常 —— 它们的 message 是业务文案（BaseException 还会按 code 走 i18n），
 * 本来就该给调用方看。</p>
 *
 * <p>改为固定文案的：Exception / RuntimeException / ServletException /
 * HttpRequestMethodNotSupportedException / JsonParseException /
 * HttpMessageNotReadableException / ExpressionException —— 它们的 message 由框架或
 * 底层库拼装，内容可能包含 SQL 片段、表名列名、请求体原文、SpEL 表达式文本、
 * 绝对路径与内部类名。原先原样回显等于把内部结构与未脱敏入参交给调用方。</p>
 *
 * <p>代价如实说明：线上排障不再能从响应体直接看到根因，须看服务端日志
 * （本类所有分支都带请求 URI 与完整堆栈，日志侧信息不丢）。</p>
 *
 */
@Slf4j
@RestControllerAdvice
// 300：全局兜底：必须低于所有域专属 advice（100/200），但高于「无序=最低优先级」，
// 否则与同样无序的 advice 平级、由 bean 注册顺序决定谁命中，响应口径不确定。
@Order(300)
public class GlobalExceptionHandler {

    /**
     * 框架/基础设施异常的对外统一文案。
     *
     * <p>只用于「message 由框架或底层库拼装」的分支；业务异常分支不共用它，
     * 那些分支回显的是写给人看的业务提示。</p>
     */
    private static final String SYSTEM_ERROR_MESSAGE = "系统处理异常，请联系管理员";

    /**
     * 请求方式不支持
     *
     * <p>20261224-chenweihua：请求方法不匹配属于客户端调用问题（扫描器探测、浏览器直接访问 POST 接口等），
     * 不是服务端故障，原 log.error 会持续刷错误日志干扰告警；降为 WARN 并保留 URI 与方法便于排查。</p>
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public R<Void> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException e,
                                                       HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',不支持'{}'请求", requestURI, e.getMethod());
        return R.fail(HttpStatus.HTTP_BAD_METHOD, "请求方法不被支持");
    }

    /**
     * 静默处理 NoHandlerFoundException，避免前端调用不存在接口时后端报错
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.NOT_FOUND)
    public R<Void> handleNoHandlerFoundException(NoHandlerFoundException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.info("请求地址'{}'不存在", requestURI);
        return R.fail(HttpStatus.HTTP_NOT_FOUND, "接口不存在");
    }

    /**
     * Spring 6 在静态资源映射开启时，未匹配到 Controller 会抛
     * NoResourceFoundException（不再是 NoHandlerFoundException），原先落到未知异常 ERROR。
     * 与 NoHandlerFoundException 同样按 404 静默返回。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.NOT_FOUND)
    public R<Void> handleNoResourceFoundException(NoResourceFoundException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.info("请求地址'{}'不存在", requestURI);
        return R.fail(HttpStatus.HTTP_NOT_FOUND, "接口不存在");
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(ServiceException.class)
    public R<Void> handleServiceException(ServiceException e, HttpServletRequest request) {
        // ServiceException 是主规范 §1.3 指定的入参校验/业务规则违反异常，属预期内失败。
        // 记 WARN 而非 ERROR+堆栈：ADR-0007 §5 要求业务异常记 message 与上下文参数。
        // 原先 log.error(msg, e) 会让每次表单填错、每次正常权限拦截都产生一条服务端故障级
        // 日志与整页堆栈，把真正的未知异常淹掉，告警侧也无法区分「用户输错」与「系统坏了」。
        // detailMessage 是既有的内部调试字段，非空时一并输出，避免丢掉定位信息。
        Integer code = e.getCode();
        if (StringUtils.isNotBlank(e.getDetailMessage())) {
            log.warn("请求地址'{}',业务异常: code={}, message={}, detail={}",
                    request.getRequestURI(), code, e.getMessage(), e.getDetailMessage());
        } else {
            log.warn("请求地址'{}',业务异常: code={}, message={}",
                    request.getRequestURI(), code, e.getMessage());
        }
        return ObjectUtil.isNotNull(code) ? R.fail(code, e.getMessage()) : R.fail(e.getMessage());
    }

    /**
     * 模块化业务异常（BaseException 子类）
     *
     * 新增。
     *
     * 背景：TenantException / FileException 都继承 BaseException（→ RuntimeException），
     * 而本类原先只按UserException / ServiceException 这些具体子类注册 handler，
     * 于是它们全部落到兜底的 handleRuntimeException，被记成「发生未知异常」并打整页堆栈。
     *
     * 两个具体后果：
     * 1. 日志噪音。租户校验失败是用户输入问题（tenantId 没传/传空），
     *    属于正常的业务拒绝，记 ERROR + 145 行堆栈会淹没真正的系统故障。
     * 2. 排查误导。「未知异常」会让人往框架层、序列化、代理方向找，
     *    而实际根因只是请求体里少一个字段。
     *
     * 注意返回体仍用 e.getMessage()：BaseException.getMessage() 内部会先按 code 走
     * MessageUtils i18n，TenantException("tenant.number.not.blank") 这种
     * 传 key 作 defaultMessage 的用法才能拿到「租户编号不能为空」中文文案；
     * 一旦在这里自己拼 key，日志和响应里就永远只剩 i18n key 了。
     *
     * 用 BaseException 而不是 TenantException：common-web 不依赖 common-tenant
     * （依赖方向是 tenant → web，反向引用会造成循环），
     * 且这样能一并覆盖 FileException 等同族异常。
     */
    @ExceptionHandler(BaseException.class)
    public R<Void> handleBaseModuleException(BaseException e, HttpServletRequest request) {
        log.warn("请求地址'{}',{}异常: {}", request.getRequestURI(),
            StringUtils.isBlank(e.getModule()) ? "业务" : e.getModule(), e.getMessage());
        return R.fail(e.getMessage());
    }

    /**
     * 验证码已过期
     * 修复：添加专门的处理，返回友好的错误提示给前端刷新验证码
     */
    @ExceptionHandler(CaptchaExpireException.class)
    public R<Void> handleCaptchaExpireException(CaptchaExpireException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',验证码已过期: {}", requestURI, e.getMessage());
        return R.fail(499, "验证码已过期，请点击图片刷新后重试");
    }

    /**
     * 验证码错误
     * 修复：添加专门的处理，返回友好的错误提示给前端刷新验证码
     */
    @ExceptionHandler(CaptchaException.class)
    public R<Void> handleCaptchaException(CaptchaException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',验证码错误: {}", requestURI, e.getMessage());
        return R.fail(498, "验证码错误，请重新输入");
    }

    /**
     * 用户异常（如用户不存在、账号被禁用等）
     */
    @ExceptionHandler(UserException.class)
    public R<Void> handleUserException(UserException e, HttpServletRequest request) {
        log.warn("请求地址'{}',用户认证异常: {}", request.getRequestURI(), e.getMessage());
        return R.fail(e.getMessage());
    }

    /**
     * 认证失败
     *
     * <p>20261225：用 ResponseEntity 显式声明 application/json。SSE 接口（produces=text/event-stream）的客户端
     * 只接受 text/event-stream，原先返回 R&lt;Void&gt; 时 JSON 消息转换器按 Accept 协商失败，抛
     * HttpMediaTypeNotAcceptableException，401 退化成空响应 500，NotLoginException 一路抛到 Tomcat 刷 ERROR 堆栈。
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<R<Void>> handleNotLoginException(NotLoginException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',认证失败'{}',无法访问系统资源", requestURI, e.getMessage());
        return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body(R.fail(HttpStatus.HTTP_UNAUTHORIZED, "认证失败，无法访问系统资源"));
    }

    /**
     * 权限不足异常
     *
     * 开发时间：2026-09-07
     * 作者：chenweihua
     * 说明：权限异常由于角色/权限配置问题导致，非代码实现问题
     * 需要检查用户角色分配、权限配置、菜单权限配置是否正确
     */
    @ResponseStatus(org.springframework.http.HttpStatus.FORBIDDEN)
    @ExceptionHandler(NotPermissionException.class)
    public R<Void> handleNotPermissionException(NotPermissionException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        // 记录为info级别，因为这是正常的权限控制行为
        log.info("请求地址'{}',权限不足: {}", requestURI, e.getMessage());
        return R.fail(HttpStatus.HTTP_FORBIDDEN, "权限不足：" + e.getMessage());
    }

    /**
     * servlet异常
     */
    @ExceptionHandler(ServletException.class)
    public R<Void> handleServletException(ServletException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生未知异常.", requestURI, e);
        return R.fail(SYSTEM_ERROR_MESSAGE);
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public R<Void> handleBaseException(BusinessException e, HttpServletRequest request) {
        // 同 ServiceException：业务异常记 WARN + 上下文，不记 ERROR（ADR-0007 §5）。
        log.warn("请求地址'{}',业务异常: message={}", request.getRequestURI(), e.getMessage());
        return R.fail(e.getMessage());
    }

    /**
     * 请求路径中缺少必需的路径变量
     */
    @ExceptionHandler(MissingPathVariableException.class)
    public R<Void> handleMissingPathVariableException(MissingPathVariableException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.error("请求路径中缺少必需的路径变量'{}',发生系统异常.", requestURI);
        return R.fail(String.format("请求路径中缺少必需的路径变量[%s]", e.getVariableName()));
    }

    /**
     * 缺少必需的查询参数
     *
     * <p>这是客户端调用参数错误（如 /okr/stat/summary 未带 cycleId），不是服务端故障：
     * 原先没有专用 handler，落到 handleException 兜底被记成「发生未知异常」ERROR + 整页堆栈。
     * 与参数类型不匹配同一口径：记 WARN（只记参数名），响应体 code=400 提示缺哪个参数。</p>
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public R<Void> handleMissingServletRequestParameterException(MissingServletRequestParameterException e,
                                                               HttpServletRequest request) {
        log.warn("请求地址'{}',缺少必需请求参数'{}'", request.getRequestURI(), e.getParameterName());
        return R.fail(HttpStatus.HTTP_BAD_REQUEST,
                String.format("缺少必需的请求参数[%s]", e.getParameterName()));
    }

    /**
     * multipart 请求缺少必需的文件 part（如 /fe/im/message/upload 未传 file）。
     *
     * <p>20261227-chenweihua：该异常继承 ServletException，原先落到兜底分支被记成
     * 「未知异常」并返回 500；缺 part 属客户端请求格式错误，规范映射为 code=400，不改接口契约。</p>
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public R<Void> handleMissingServletRequestPartException(MissingServletRequestPartException e,
                                                            HttpServletRequest request) {
        log.warn("请求地址'{}',缺少必需文件 part'{}'", request.getRequestURI(), e.getRequestPartName());
        return R.fail(HttpStatus.HTTP_BAD_REQUEST,
                String.format("缺少必需的文件 part[%s]", e.getRequestPartName()));
    }

    /**
     * 请求参数类型不匹配
     *
     * <p>这是客户端的参数错误（如路径变量传了 "t211" 而接口要求 Long），不是服务端故障：
     * 按 ERROR 打出来会让「前端发了脏 ID」被误当成后端异常去排查，而且一次页面点击就能刷出几十条。
     * 故降为 WARN，并且只记录参数名/期望类型/实际值三个要素；返回码用 400 与
     * 「请求体 JSON 解析失败」等同类客户端错误保持一致。</p>
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public R<Void> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        Class<?> requiredType = e.getRequiredType();
        String requiredTypeName = requiredType == null ? "未知" : requiredType.getName();
        log.warn("请求参数类型不匹配'{}',参数[{}]要求类型'{}',实际输入'{}'", requestURI, e.getName(), requiredTypeName, e.getValue());
        return R.fail(HttpStatus.HTTP_BAD_REQUEST,
                String.format("请求参数类型不匹配，参数[%s]要求类型为：'%s'，但输入值为：'%s'", e.getName(), requiredTypeName, e.getValue()));
    }

    /**
     * 拦截未知的运行时异常
     */
    @ResponseStatus(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(IOException.class)
    public void handleIoException(IOException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        if (requestURI.contains("sse") || ClientDisconnectUtils.isClientDisconnect(e)) {
            // sse / 客户端主动断开：静默
            log.debug("请求地址'{}',连接中断(可忽略): {}", requestURI, e.getMessage());
            return;
        }
        log.error("请求地址'{}',连接中断", requestURI, e);
    }

    /**
     * sse 连接超时异常 不需要处理
     */
    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public void handleRuntimeException(AsyncRequestTimeoutException e) {
    }

    /**
     * 客户端中断连接（切换页/关浏览器/取消请求）时写响应失败。
     * 这是正常网络行为，禁止 ERROR + 全堆栈刷屏。
     */
    @ExceptionHandler(HttpMessageNotWritableException.class)
    public void handleHttpMessageNotWritable(HttpMessageNotWritableException e, HttpServletRequest request,
                                             HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("请求地址'{}',客户端已断开，响应写入中止: {}", requestURI, e.getMostSpecificCause().getMessage());
            return;
        }
        // SSE 长连接被客户端断开（关页/刷新/切传输通道）后，Tomcat 以 ERROR 分发重入错误页写错误体；
        // 此时原响应已按 text/event-stream 提交（Content-Type 不可再改），错误属性 Map 无法用该
        // Content-Type 序列化，抛出的正是本条异常。客户端连接已断、收不到任何内容，属正常网络行为，
        // 只记 debug，不刷 ERROR 堆栈。
        if (isSseErrorDispatch(request, response)) {
            log.debug("请求地址'{}',SSE 已断开后的错误分发响应无法序列化(可忽略): {}",
                    requestURI, e.getMostSpecificCause().getMessage());
            return;
        }
        log.error("请求地址'{}',响应序列化失败.", requestURI, e);
    }

    /**
     * 判断是否为「SSE 响应已提交后 Tomcat 的 ERROR 分发」：错误分发请求（带
     * {@code jakarta.servlet.error.request_uri}）且响应 Content-Type 已被固定为 text/event-stream。
     */
    private boolean isSseErrorDispatch(HttpServletRequest request, HttpServletResponse response) {
        if (request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) == null) {
            return false;
        }
        String contentType = response.getContentType();
        return contentType != null
                && contentType.toLowerCase(Locale.ROOT).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
    }

    /** 数字格式错误（请求体中的数字字段传入非数字）按客户端参数错误返回 400。 */
    @ExceptionHandler(NumberFormatException.class)
    public R<Void> handleNumberFormatException(NumberFormatException e, HttpServletRequest request) {
        log.warn("请求地址'{}',数字参数格式错误: {}", request.getRequestURI(), e.getMessage());
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, "请求参数格式错误");
    }

    /**
     * 拦截未知的运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    public R<Void> handleRuntimeException(RuntimeException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("请求地址'{}',客户端已断开: {}", requestURI, e.getMessage());
            return null;
        }
        // 请求体 JSON 非法被包装成 RuntimeException 时，按 400 处理。
        // 【为什么要加这一段】JsonUtils.parseObject 用 new RuntimeException(e) 把 Jackson 的
        //   JsonParseException 包了一层，而本类为 JsonParseException / HttpMessageNotReadableException
        //   都注册了 400 的 handler —— 但真正抛出来的是外层 RuntimeException，两个 handler 都匹配不上，
        //   于是「客户端把 body 写坏了」被当成「服务端未知异常」：HTTP 500 + 一整页堆栈。
        //   排查方向被引向框架层/序列化，而实际根因只是请求体不是合法 JSON
        //   （实测：curl 在 PowerShell 里被吃掉引号，body 变成 {username:admin,...}）。
        // 【修法】沿 cause 链找一次：找到 JSON 解析类异常就按 400 返回，与「直接抛」的场景口径一致。
        Throwable jsonCause = findJsonParseCause(e);
        if (jsonCause != null) {
            log.warn("请求地址'{}', 请求体 JSON 解析失败: {}", requestURI, jsonCause.getMessage());
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, "请求数据格式错误（JSON 解析失败）");
        }
        log.error("请求地址'{}',发生未知异常.", requestURI, e);
        return R.fail(SYSTEM_ERROR_MESSAGE);
    }

    /**
     * 新增：沿 cause 链找 JSON 解析类异常（最多 5 层）。
     *
     * <p><b>为什么要找</b>：本类对 {@code JsonParseException} / {@code HttpMessageNotReadableException}
     * 都注册了「400 请求格式错误」的 handler，但工具类（{@code JsonUtils.parseObject}）
     * 会把解析失败包成 {@code RuntimeException} 再抛 ⇒ handler 匹配不上，
     * 请求体格式错误被降级成 500 未知异常。这里把被包住的根因捞出来，
     * 让两类场景返回同样的结果。</p>
     *
     * @param throwable 原始异常
     * @return 找到的 JSON 解析类异常；没有则返回 null
     */
    private Throwable findJsonParseCause(Throwable throwable) {
        Throwable current = throwable;
        for (int depth = 0; depth < 5 && current != null; depth++) {
            if (current instanceof JsonParseException || current instanceof HttpMessageNotReadableException) {
                return current;
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * 系统异常
     */
    @ExceptionHandler(Exception.class)
    public R<Void> handleException(Exception e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("请求地址'{}',客户端已断开: {}", requestURI, e.getMessage());
            return null;
        }
        log.error("请求地址'{}',发生系统异常.", requestURI, e);
        return R.fail(SYSTEM_ERROR_MESSAGE);
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(BindException.class)
    public R<Void> handleBindException(BindException e) {
        log.error(e.getMessage());
        String message = StreamUtils.join(e.getAllErrors(), DefaultMessageSourceResolvable::getDefaultMessage, ", ");
        return R.fail(message);
    }

    /**
     * 参数校验异常（@Validated 单参数校验）
     *
     * <p>同下面的 MethodArgumentNotValidException：校验不通过是调用方传错了参数，
     * 用 WARN 记录摘要即可，堆栈级别的 ERROR 只会淹没真正的服务端故障。</p>
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public R<Void> constraintViolationException(ConstraintViolationException e) {
        String message = StreamUtils.join(e.getConstraintViolations(), ConstraintViolation::getMessage, ", ");
        log.warn("请求参数校验失败: {}", message);
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
    }

    /**
     * 自定义验证异常
     *
     * <p>原先 log.error(e.getMessage()) 打的是 Spring 组装的长文本（含方法签名、目标类、
     * 字段完整类型链），一次脏参数就是一大段 ERROR。这里只保留「哪个字段、为什么不合法」。
     * 典型来源：前端把 Long 字段传成了 "u1"/"t211" 这类字符串主键。</p>
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = StreamUtils.join(e.getBindingResult().getAllErrors(), DefaultMessageSourceResolvable::getDefaultMessage, ", ");
        log.warn("请求参数校验失败: {}", message);
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
    }

    /**
     * 方法参数校验异常 用于处理 @Validated 注解
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public R<Void> handlerMethodValidationException(HandlerMethodValidationException e) {
        String message = StreamUtils.join(e.getAllErrors(), MessageSourceResolvable::getDefaultMessage, ", ");
        log.warn("请求参数校验失败: {}", message);
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
    }

    /**
     * JSON 解析异常（Jackson 在处理 JSON 格式出错时抛出）
     * 可能是请求体格式非法，也可能是服务端反序列化失败
     */
    @ExceptionHandler(JsonParseException.class)
    public R<Void> handleJsonParseException(JsonParseException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}' 发生 JSON 解析异常", requestURI, e);
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, "请求数据格式错误（JSON 解析失败）");
    }

    /**
     * 请求体读取异常（通常是请求参数格式非法、字段类型不匹配等）
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public R<Void> handleHttpMessageNotReadableException(HttpMessageNotReadableException e, HttpServletRequest request) {
        log.error("请求地址'{}', 参数解析失败", request.getRequestURI(), e);
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, "请求参数格式错误");
    }

    /**
     * SpEL 表达式相关异常
     */
    @ExceptionHandler(ExpressionException.class)
    public R<Void> handleSpelException(ExpressionException e, HttpServletRequest request) {
        log.error("请求地址'{}'，SpEL解析异常", request.getRequestURI(), e);
        return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "表达式解析失败");
    }

}