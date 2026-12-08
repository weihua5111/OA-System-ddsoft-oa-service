package org.flowengine.community.common.exception;

/**
 * 社区模块业务异常
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第五章5.1节要求：
 * - 每个模块必须自定义本模块业务异常
 * </p>
 */
public class CommunityBusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;

    public CommunityBusinessException(String message) {
        super(message);
        this.code = "COMMUNITY_ERROR";
    }

    public CommunityBusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public CommunityBusinessException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    // ==================== 文章异常 ====================

    public static CommunityBusinessException articleNotFound() {
        return new CommunityBusinessException("ARTICLE_NOT_FOUND", "文章不存在");
    }

    public static CommunityBusinessException articleNotPublished() {
        return new CommunityBusinessException("ARTICLE_NOT_PUBLISHED", "文章未发布");
    }

    public static CommunityBusinessException articleCreateFailed(String reason) {
        return new CommunityBusinessException("ARTICLE_CREATE_FAILED", "文章创建失败: " + reason);
    }

    public static CommunityBusinessException articleDeleteFailed(String reason) {
        return new CommunityBusinessException("ARTICLE_DELETE_FAILED", "文章删除失败: " + reason);
    }

    public static CommunityBusinessException articleAuditFailed(String reason) {
        return new CommunityBusinessException("ARTICLE_AUDIT_FAILED", "文章审核失败: " + reason);
    }

    // ==================== 评论异常 ====================

    public static CommunityBusinessException commentNotFound() {
        return new CommunityBusinessException("COMMENT_NOT_FOUND", "评论不存在");
    }

    public static CommunityBusinessException commentPublishFailed(String reason) {
        return new CommunityBusinessException("COMMENT_PUBLISH_FAILED", "评论发布失败: " + reason);
    }

    public static CommunityBusinessException commentAuditFailed(String reason) {
        return new CommunityBusinessException("COMMENT_AUDIT_FAILED", "评论审核失败: " + reason);
    }

    // ==================== 问答异常 ====================

    public static CommunityBusinessException questionNotFound() {
        return new CommunityBusinessException("QUESTION_NOT_FOUND", "问答问题不存在");
    }

    public static CommunityBusinessException questionCreateFailed(String reason) {
        return new CommunityBusinessException("QUESTION_CREATE_FAILED", "问答发布失败: " + reason);
    }

    public static CommunityBusinessException answerNotFound() {
        return new CommunityBusinessException("ANSWER_NOT_FOUND", "回答不存在");
    }

    public static CommunityBusinessException answerCreateFailed(String reason) {
        return new CommunityBusinessException("ANSWER_CREATE_FAILED", "回答发布失败: " + reason);
    }

    // ==================== 投票异常 ====================

    public static CommunityBusinessException voteNotFound() {
        return new CommunityBusinessException("VOTE_NOT_FOUND", "投票不存在");
    }

    public static CommunityBusinessException voteNotStarted() {
        return new CommunityBusinessException("VOTE_NOT_STARTED", "投票尚未开始");
    }

    public static CommunityBusinessException voteEnded() {
        return new CommunityBusinessException("VOTE_ENDED", "投票已结束");
    }

    public static CommunityBusinessException voteAlreadyAnswered() {
        return new CommunityBusinessException("VOTE_ALREADY_ANSWERED", "您已参与该投票");
    }

    public static CommunityBusinessException voteNotParticipated() {
        return new CommunityBusinessException("VOTE_NOT_PARTICIPATED", "您还没有投票");
    }

    public static CommunityBusinessException voteCreateFailed(String reason) {
        return new CommunityBusinessException("VOTE_CREATE_FAILED", "投票创建失败: " + reason);
    }

    public static CommunityBusinessException voteStateNoBackOff() {
        return new CommunityBusinessException("VOTE_STATE_NO_BACK_OFF", "投票状态不能回退");
    }

    public static CommunityBusinessException voteStateIsStart() {
        return new CommunityBusinessException("VOTE_STATE_IS_START", "投票已经开始");
    }

    public static CommunityBusinessException voteStateIsNotStart() {
        return new CommunityBusinessException("VOTE_STATE_IS_NOT_START", "投票还没有开始");
    }

    public static CommunityBusinessException voteStateIsEnd() {
        return new CommunityBusinessException("VOTE_STATE_IS_END", "投票已经结束");
    }

    public static CommunityBusinessException voteCannotUpdate() {
        return new CommunityBusinessException("VOTE_CANNOT_UPDATE", "投票已经不能修改");
    }

    public static CommunityBusinessException voteActivitySameNotEnd() {
        return new CommunityBusinessException("VOTE_ACTIVITY_SAME_NOT_END", "该活动还存在未结束的投票");
    }

    public static CommunityBusinessException voteStartTimeTooEarly() {
        return new CommunityBusinessException("VOTE_START_TIME_TOO_EARLY", "开始时间不能小于当前时间");
    }

    public static CommunityBusinessException voteBeyondMaxNum() {
        return new CommunityBusinessException("VOTE_BEYOND_MAX_NUM", "超过最大投票项限制");
    }

    public static CommunityBusinessException voteBeyondMinNum() {
        return new CommunityBusinessException("VOTE_BEYOND_MIN_NUM", "小于最小投票项限制");
    }

    public static CommunityBusinessException voteNoAuthAccess() {
        return new CommunityBusinessException("VOTE_NO_AUTH_ACCESS", "没有权限访问该投票");
    }

    public static CommunityBusinessException voteNoAuthUpdate() {
        return new CommunityBusinessException("VOTE_NO_AUTH_UPDATE", "没有权限操作该投票");
    }

    public static CommunityBusinessException voteNoAuthSubmit() {
        return new CommunityBusinessException("VOTE_NO_AUTH_SUBMIT", "没有权限提交投票");
    }

    // ==================== 活动异常 ====================

    public static CommunityBusinessException activityNotFound() {
        return new CommunityBusinessException("ACTIVITY_NOT_FOUND", "活动不存在");
    }

    public static CommunityBusinessException activityFull() {
        return new CommunityBusinessException("ACTIVITY_FULL", "活动报名人数已满");
    }

    public static CommunityBusinessException activityRegistrationFailed(String reason) {
        return new CommunityBusinessException("ACTIVITY_REGISTRATION_FAILED", "活动报名失败: " + reason);
    }

    public static CommunityBusinessException activitySigninFailed(String reason) {
        return new CommunityBusinessException("ACTIVITY_SIGNIN_FAILED", "活动签到失败: " + reason);
    }

    public static CommunityBusinessException workNotFound() {
        return new CommunityBusinessException("WORK_NOT_FOUND", "作品不存在");
    }

    public static CommunityBusinessException workUploadFailed(String reason) {
        return new CommunityBusinessException("WORK_UPLOAD_FAILED", "作品上传失败: " + reason);
    }

    // ==================== 用户异常 ====================

    public static CommunityBusinessException userNotFound() {
        return new CommunityBusinessException("USER_NOT_FOUND", "用户不存在");
    }

    public static CommunityBusinessException alreadyFollowed() {
        return new CommunityBusinessException("ALREADY_FOLLOWED", "已关注该用户");
    }

    public static CommunityBusinessException cannotFollowSelf() {
        return new CommunityBusinessException("CANNOT_FOLLOW_SELF", "不能关注自己");
    }

    public static CommunityBusinessException alreadyLiked() {
        return new CommunityBusinessException("ALREADY_LIKED", "已点赞");
    }

    public static CommunityBusinessException alreadyFavorited() {
        return new CommunityBusinessException("ALREADY_FAVORITED", "已收藏");
    }

    // ==================== 问卷/试卷异常 ====================

    public static CommunityBusinessException questionnaireNotFound() {
        return new CommunityBusinessException("QUESTIONNAIRE_NOT_FOUND", "问卷不存在");
    }

    public static CommunityBusinessException questionnaireCreateFailed(String reason) {
        return new CommunityBusinessException("QUESTIONNAIRE_CREATE_FAILED", "问卷创建失败: " + reason);
    }

    public static CommunityBusinessException testpaperNotFound() {
        return new CommunityBusinessException("TESTPAPER_NOT_FOUND", "试卷不存在");
    }

    public static CommunityBusinessException testpaperCreateFailed(String reason) {
        return new CommunityBusinessException("TESTPAPER_CREATE_FAILED", "试卷创建失败: " + reason);
    }

    public static CommunityBusinessException alreadySubmitted() {
        return new CommunityBusinessException("ALREADY_SUBMITTED", "您已提交过该问卷/试卷");
    }

    // ==================== 知识库异常 ====================

    public static CommunityBusinessException knowledgeColumnNotFound() {
        return new CommunityBusinessException("KNOWLEDGE_COLUMN_NOT_FOUND", "知识栏目不存在");
    }

    public static CommunityBusinessException knowledgeClassNotFound() {
        return new CommunityBusinessException("KNOWLEDGE_CLASS_NOT_FOUND", "知识分类不存在");
    }

    // ==================== 通用异常 ====================

    public static CommunityBusinessException idempotentReject() {
        return new CommunityBusinessException("IDEMPOTENT_REJECT", "请求过于频繁，请稍后重试");
    }

    public static CommunityBusinessException systemBusy() {
        return new CommunityBusinessException("SYSTEM_BUSY", "系统繁忙，请稍后重试");
    }

    public static CommunityBusinessException unauthorized() {
        return new CommunityBusinessException("UNAUTHORIZED", "未授权，请先登录");
    }

    public static CommunityBusinessException permissionDenied() {
        return new CommunityBusinessException("PERMISSION_DENIED", "权限不足");
    }

    public static CommunityBusinessException paramInvalid(String paramName) {
        return new CommunityBusinessException("PARAM_INVALID", "参数无效: " + paramName);
    }

    public static CommunityBusinessException paramRequired(String paramName) {
        return new CommunityBusinessException("PARAM_REQUIRED", "参数不能为空: " + paramName);
    }
}
