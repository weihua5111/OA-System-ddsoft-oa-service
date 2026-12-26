package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiRules;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 组织治理域（org.*）能力处理器：6 个只读能力（JDBC 直查）+ 19 个写能力（经 Action 网关透传）。
 *
 * <p>统一约束：
 * <ul>
 *   <li>只读能力只查当前租户（tenant_id = ctx.tenantId()），过滤字段全部可选，schema required 为空；</li>
 *   <li>写能力一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：权限/Schema/风险/HITL/
 *       幂等/审计全部由网关承担，能力侧不校验不拼参、不直写业务表；</li>
 *   <li>能力码与契约动作码逐字同名；网关拒绝（如 L4 动作返回 ACTION_AGENT_FORBIDDEN）原样返回。</li>
 * </ul>
 */
@Configuration
public class OaOrgCapabilities {

    // ---------------- read schemas ----------------

    private static final String ORG_DEPT_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"部门名称或机构编码关键词，可空\"},"
            + "\"parentId\":{\"type\":\"string\",\"description\":\"上级部门ID过滤，可空\"},"
            + "\"deptId\":{\"type\":\"string\",\"description\":\"部门ID过滤，可空\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤：0正常 1停用，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String ORG_TREE_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"rootId\":{\"type\":\"string\",\"description\":\"子树根部门ID，可空\"},"
            + "\"parentId\":{\"type\":\"string\",\"description\":\"子树根部门ID（rootId 别名），可空\"},"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"部门名称或机构编码关键词，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"返回树节点总数上限，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String ORG_POSITION_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"岗位名称或编码关键词，可空\"},"
            + "\"postId\":{\"type\":\"string\",\"description\":\"岗位ID过滤，可空\"},"
            + "\"deptId\":{\"type\":\"string\",\"description\":\"所属部门ID过滤，可空\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤：0正常 1停用，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String ORG_ROLE_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"角色名称或权限字符关键词，可空\"},"
            + "\"roleId\":{\"type\":\"string\",\"description\":\"角色ID过滤，可空\"},"
            + "\"roleKey\":{\"type\":\"string\",\"description\":\"角色权限字符过滤，可空\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤：0正常 1停用，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String ORG_USER_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"账号/姓名/手机号关键词，可空\"},"
            + "\"deptId\":{\"type\":\"string\",\"description\":\"部门ID过滤，可空\"},"
            + "\"userId\":{\"type\":\"string\",\"description\":\"用户ID过滤，可空\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤：0正常 1停用，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String ORG_USER_ROLE_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"userId\":{\"type\":\"string\",\"description\":\"用户ID，缺省为当前员工\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    // ---------------- write schemas ----------------

    private static final String ORG_DEPT_CREATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"deptName\":{\"type\":\"string\",\"description\":\"部门名称，必填\"},"
            + "\"orderNum\":{\"type\":\"integer\",\"description\":\"显示顺序，必填\"},"
            + "\"parentId\":{\"type\":[\"string\",\"integer\"],\"description\":\"上级部门ID，0或空为顶级部门\"},"
            + "\"deptCode\":{\"type\":\"string\",\"description\":\"机构编码（6-8位数字），空则自动生成\"},"
            + "\"deptLevel\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10,\"description\":\"部门级别（1-10）\"},"
            + "\"deptCategory\":{\"type\":\"string\",\"description\":\"部门类别编码\"},"
            + "\"leader\":{\"type\":[\"string\",\"integer\"],\"description\":\"负责人用户ID\"},"
            + "\"deputyLeader\":{\"type\":\"string\",\"description\":\"副负责人用户ID JSON 数组，如 [1,2]\"},"
            + "\"clerk\":{\"type\":\"string\",\"description\":\"部门文员用户ID JSON 数组，如 [1,2]\"},"
            + "\"phone\":{\"type\":\"string\",\"description\":\"联系电话\"},"
            + "\"email\":{\"type\":\"string\",\"description\":\"邮箱\"},"
            + "\"address\":{\"type\":\"string\",\"description\":\"地址\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用\"},"
            + "\"isEnable\":{\"type\":\"string\",\"description\":\"是否启用：0启用 1停用\"},"
            + "\"isApprove\":{\"type\":\"string\",\"description\":\"是否审批：Y是 N否\"},"
            + "\"approvers\":{\"type\":\"string\",\"description\":\"审批人员枚举，逗号分隔：LEADER/DEPUTY_LEADER/CLERK\"},"
            + "\"belongDeptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"归属部门ID\"}},\"required\":[]}";

    private static final String ORG_DEPT_UPDATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"部门ID兼容字段\"},"
            + "\"deptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"部门ID，必填（未传时回退 id）\"},"
            + "\"deptName\":{\"type\":\"string\",\"description\":\"部门名称\"},"
            + "\"orderNum\":{\"type\":\"integer\",\"description\":\"显示顺序\"},"
            + "\"parentId\":{\"type\":[\"string\",\"integer\"],\"description\":\"上级部门ID\"},"
            + "\"deptCode\":{\"type\":\"string\",\"description\":\"机构编码\"},"
            + "\"deptLevel\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10,\"description\":\"部门级别（1-10）\"},"
            + "\"deptCategory\":{\"type\":\"string\",\"description\":\"部门类别编码\"},"
            + "\"leader\":{\"type\":[\"string\",\"integer\"],\"description\":\"负责人用户ID\"},"
            + "\"deputyLeader\":{\"type\":\"string\",\"description\":\"副负责人用户ID JSON 数组\"},"
            + "\"clerk\":{\"type\":\"string\",\"description\":\"部门文员用户ID JSON 数组\"},"
            + "\"phone\":{\"type\":\"string\",\"description\":\"联系电话\"},"
            + "\"email\":{\"type\":\"string\",\"description\":\"邮箱\"},"
            + "\"address\":{\"type\":\"string\",\"description\":\"地址\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用\"},"
            + "\"isEnable\":{\"type\":\"string\",\"description\":\"是否启用：0启用 1停用\"},"
            + "\"isApprove\":{\"type\":\"string\",\"description\":\"是否审批：Y是 N否\"},"
            + "\"approvers\":{\"type\":\"string\",\"description\":\"审批人员枚举，逗号分隔\"},"
            + "\"belongDeptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"归属部门ID\"}},\"required\":[]}";

    private static final String ORG_DEPT_DELETE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"部门ID兼容字段\"},"
            + "\"deptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"部门ID，必填（未传时回退 id）\"}},\"required\":[]}";

    private static final String ORG_POSITION_CREATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"deptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"所属部门ID，必填\"},"
            + "\"postCode\":{\"type\":\"string\",\"description\":\"岗位编码，必填\"},"
            + "\"postName\":{\"type\":\"string\",\"description\":\"岗位名称，必填\"},"
            + "\"postSort\":{\"type\":\"integer\",\"description\":\"显示顺序，必填\"},"
            + "\"belongDeptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"归属部门ID\"},"
            + "\"postCategory\":{\"type\":\"string\",\"description\":\"岗位类别编码\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用，缺省 0\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},\"required\":[]}";

    private static final String ORG_POSITION_UPDATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"岗位ID兼容字段\"},"
            + "\"postId\":{\"type\":[\"string\",\"integer\"],\"description\":\"岗位ID，必填（未传时回退 id）\"},"
            + "\"deptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"所属部门ID\"},"
            + "\"postCode\":{\"type\":\"string\",\"description\":\"岗位编码\"},"
            + "\"postName\":{\"type\":\"string\",\"description\":\"岗位名称\"},"
            + "\"postSort\":{\"type\":\"integer\",\"description\":\"显示顺序\"},"
            + "\"belongDeptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"归属部门ID\"},"
            + "\"postCategory\":{\"type\":\"string\",\"description\":\"岗位类别编码\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},\"required\":[]}";

    private static final String ORG_POSITION_DELETE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"postIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"待删除岗位ID列表（也可传逗号分隔字符串）\"},"
            + "\"postId\":{\"type\":[\"string\",\"integer\"],\"description\":\"单个待删除岗位ID\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"单个待删除岗位ID兼容字段\"}},\"required\":[]}";

    private static final String ORG_ROLE_CREATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"roleName\":{\"type\":\"string\",\"description\":\"角色名称，必填\"},"
            + "\"roleKey\":{\"type\":\"string\",\"description\":\"角色权限字符，必填\"},"
            + "\"roleSort\":{\"type\":\"integer\",\"description\":\"显示顺序，必填\"},"
            + "\"dataScope\":{\"type\":\"string\",\"enum\":[\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"],\"description\":\"数据范围：1全部 2自定 3本部门 4本部门及以下 5仅本人 6部门及以下或本人\"},"
            + "\"menuCheckStrictly\":{\"type\":\"boolean\",\"description\":\"菜单树选择项是否关联显示\"},"
            + "\"deptCheckStrictly\":{\"type\":\"boolean\",\"description\":\"部门树选择项是否关联显示\"},"
            + "\"menuIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"关联菜单ID列表，可空，缺省空数组\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用，缺省 0\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},\"required\":[]}";

    private static final String ORG_ROLE_UPDATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID兼容字段\"},"
            + "\"roleId\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID，必填（未传时回退 id）\"},"
            + "\"roleName\":{\"type\":\"string\",\"description\":\"角色名称\"},"
            + "\"roleKey\":{\"type\":\"string\",\"description\":\"角色权限字符\"},"
            + "\"roleSort\":{\"type\":\"integer\",\"description\":\"显示顺序\"},"
            + "\"dataScope\":{\"type\":\"string\",\"enum\":[\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"],\"description\":\"数据范围 1-6\"},"
            + "\"menuCheckStrictly\":{\"type\":\"boolean\",\"description\":\"菜单树选择项是否关联显示\"},"
            + "\"deptCheckStrictly\":{\"type\":\"boolean\",\"description\":\"部门树选择项是否关联显示\"},"
            + "\"menuIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"关联菜单ID列表，必填：更新会按此重建角色菜单授权，空数组表示清空\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},\"required\":[]}";

    private static final String ORG_ROLE_DELETE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"roleIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"待删除角色ID列表（也可传逗号分隔字符串）\"},"
            + "\"roleId\":{\"type\":[\"string\",\"integer\"],\"description\":\"单个待删除角色ID\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"单个待删除角色ID兼容字段\"}},\"required\":[]}";

    private static final String ORG_ROLE_STATUS_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID兼容字段\"},"
            + "\"roleId\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID，必填（未传时回退 id）\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"目标状态：0正常 1停用，必填\"}},\"required\":[]}";

    private static final String ORG_ROLE_DATA_SCOPE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID兼容字段\"},"
            + "\"roleId\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID，必填（未传时回退 id）\"},"
            + "\"dataScope\":{\"type\":\"string\",\"enum\":[\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"],\"description\":\"数据范围：1全部 2自定 3本部门 4本部门及以下 5仅本人 6部门及以下或本人\"},"
            + "\"deptIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"自定数据权限部门ID列表；dataScope=2 时必填，缺省空数组\"},"
            + "\"deptCheckStrictly\":{\"type\":\"boolean\",\"description\":\"部门树选择项是否关联显示\"},"
            + "\"menuCheckStrictly\":{\"type\":\"boolean\",\"description\":\"菜单树选择项是否关联显示\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},\"required\":[]}";

    private static final String ORG_ROLE_AUTH_GRANT_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID兼容字段\"},"
            + "\"roleId\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID，必填（未传时回退 id）\"},"
            + "\"userIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"授权用户ID列表，必填（也可传逗号分隔字符串）\"}},\"required\":[]}";

    private static final String ORG_ROLE_AUTH_REVOKE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID兼容字段\"},"
            + "\"roleId\":{\"type\":[\"string\",\"integer\"],\"description\":\"角色ID，必填（未传时回退 id）\"},"
            + "\"userIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"取消授权用户ID列表，必填（也可传逗号分隔字符串）\"}},\"required\":[]}";

    private static final String ORG_USER_CREATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"userName\":{\"type\":\"string\",\"description\":\"登录账号，必填\"},"
            + "\"nickName\":{\"type\":\"string\",\"description\":\"用户昵称，必填\"},"
            + "\"password\":{\"type\":\"string\",\"description\":\"初始明文密码，必填\"},"
            + "\"deptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"所属部门ID\"},"
            + "\"phonenumber\":{\"type\":\"string\",\"description\":\"手机号码\"},"
            + "\"phone\":{\"type\":\"string\",\"description\":\"手机号码（phonenumber 别名）\"},"
            + "\"email\":{\"type\":\"string\",\"description\":\"邮箱\"},"
            + "\"sex\":{\"type\":\"string\",\"enum\":[\"0\",\"1\",\"2\"],\"description\":\"性别：0男 1女 2未知\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"},"
            + "\"roleIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"角色ID列表\"},"
            + "\"postIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"岗位ID列表\"},"
            + "\"userType\":{\"type\":\"string\",\"description\":\"用户类型（sys_user系统用户）\"},"
            + "\"employeeNo\":{\"type\":\"string\",\"description\":\"工号\"},"
            + "\"userLevel\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10,\"description\":\"用户级别（1-10）\"},"
            + "\"education\":{\"type\":\"string\",\"description\":\"学历\"},"
            + "\"address\":{\"type\":\"string\",\"description\":\"地址\"},"
            + "\"idCard\":{\"type\":\"string\",\"description\":\"身份证号\"},"
            + "\"entryDate\":{\"type\":\"string\",\"description\":\"入职日期 yyyy-MM-dd\"},"
            + "\"formalDate\":{\"type\":\"string\",\"description\":\"转正日期 yyyy-MM-dd\"},"
            + "\"extUserType\":{\"type\":\"string\",\"description\":\"用户类型（普通用户/部门经理/分管领导/部门负责人/公司负责人）\"},"
            + "\"mainPostDeptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"主岗位公司部门ID\"},"
            + "\"otherPostDeptIds\":{\"type\":\"string\",\"description\":\"兼任岗位公司部门ID，多个逗号分隔\"},\"required\":[]}";

    private static final String ORG_USER_UPDATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户ID（上下文注入，通常无需填写）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID兼容字段\"},"
            + "\"userId\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID，必填（未传时回退 id）\"},"
            + "\"deptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"所属部门ID\"},"
            + "\"userName\":{\"type\":\"string\",\"description\":\"登录账号\"},"
            + "\"nickName\":{\"type\":\"string\",\"description\":\"用户昵称\"},"
            + "\"phonenumber\":{\"type\":\"string\",\"description\":\"手机号码\"},"
            + "\"phone\":{\"type\":\"string\",\"description\":\"手机号码（phonenumber 别名）\"},"
            + "\"email\":{\"type\":\"string\",\"description\":\"邮箱\"},"
            + "\"sex\":{\"type\":\"string\",\"enum\":[\"0\",\"1\",\"2\"],\"description\":\"性别：0男 1女 2未知\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"},"
            + "\"roleIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"角色ID列表（传入会按此重建用户角色）\"},"
            + "\"postIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"岗位ID列表\"},"
            + "\"userType\":{\"type\":\"string\",\"description\":\"用户类型\"},"
            + "\"employeeNo\":{\"type\":\"string\",\"description\":\"工号\"},"
            + "\"userLevel\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10,\"description\":\"用户级别（1-10）\"},"
            + "\"education\":{\"type\":\"string\",\"description\":\"学历\"},"
            + "\"address\":{\"type\":\"string\",\"description\":\"地址\"},"
            + "\"idCard\":{\"type\":\"string\",\"description\":\"身份证号\"},"
            + "\"entryDate\":{\"type\":\"string\",\"description\":\"入职日期 yyyy-MM-dd\"},"
            + "\"formalDate\":{\"type\":\"string\",\"description\":\"转正日期 yyyy-MM-dd\"},"
            + "\"extUserType\":{\"type\":\"string\",\"description\":\"用户类型扩展\"},"
            + "\"mainPostDeptId\":{\"type\":[\"string\",\"integer\"],\"description\":\"主岗位公司部门ID\"},"
            + "\"otherPostDeptIds\":{\"type\":\"string\",\"description\":\"兼任岗位公司部门ID，多个逗号分隔\"},\"required\":[]}";

    private static final String ORG_USER_DELETE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"userIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"待删除用户ID列表（也可传逗号分隔字符串）\"},"
            + "\"userId\":{\"type\":[\"string\",\"integer\"],\"description\":\"单个待删除用户ID\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"单个待删除用户ID兼容字段\"}},\"required\":[]}";

    private static final String ORG_USER_STATUS_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID兼容字段\"},"
            + "\"userId\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID，必填（未传时回退 id）\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"目标状态：0正常 1停用，必填\"}},\"required\":[]}";

    private static final String ORG_USER_RESET_PWD_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID兼容字段\"},"
            + "\"userId\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID，必填（未传时回退 id）\"},"
            + "\"rawPassword\":{\"type\":\"string\",\"description\":\"新明文密码，必填（服务端 BCrypt 后落库）\"},"
            + "\"password\":{\"type\":\"string\",\"description\":\"新明文密码（rawPassword 别名）\"}},\"required\":[]}";

    private static final String ORG_USER_ROLE_GRANT_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID兼容字段\"},"
            + "\"userId\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户ID，必填（未传时回退 id）\"},"
            + "\"roleIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"授权角色ID列表，必填（也可传逗号分隔字符串）\"}},\"required\":[]}";

    // ---------------- helpers ----------------

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，组织治理写能力不可用");
        }
        return gateway;
    }

    /** 统一委派：经 Action 网关真实执行（dryRun=false），独立幂等键；网关拒绝原样返回。 */
    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              Map<String, Object> args, String actionCode) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    // ---------------- read capabilities (JDBC, current tenant) ----------------

    @Bean
    WaCapabilityHandler oaOrgDeptQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("org.dept.query", "查询部门",
                "查询当前租户部门列表（支持关键词/上级部门/部门ID/状态过滤，返回部门ID、上级部门、名称、编码、负责人、排序、状态）",
                "组织", "READ", ORG_DEPT_QUERY_SCHEMA, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    Long parentId = OaCapabilitySupport.longArg(args, "parentId", false);
                    Long deptId = OaCapabilitySupport.longArg(args, "deptId", false);
                    String status = OaCapabilitySupport.str(args, "status", false, 4);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT dept_id, parent_id, dept_name, dept_code, leader, order_num, status "
                                    + "FROM sys_dept WHERE del_flag = '0' AND tenant_id = :t "
                                    + "AND (:kw = '' OR dept_name ILIKE :like OR COALESCE(dept_code, '') ILIKE :like) "
                                    + "AND (CAST(:parentId AS BIGINT) IS NULL OR parent_id = :parentId) "
                                    + "AND (CAST(:deptId AS BIGINT) IS NULL OR dept_id = :deptId) "
                                    + "AND (:status = '' OR status = :status) "
                                    + "ORDER BY order_num ASC NULLS LAST, dept_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%")
                                    .addValue("parentId", parentId).addValue("deptId", deptId)
                                    .addValue("status", status).addValue("lim", limit), (rs, i) -> {
                                        Object parent = rs.getObject("parent_id");
                                        Object leader = rs.getObject("leader");
                                        return OaCapabilitySupport.mapOf(
                                                "deptId", String.valueOf(rs.getLong("dept_id")),
                                                "parentId", parent == null ? null : String.valueOf(parent),
                                                "deptName", rs.getString("dept_name"),
                                                "deptCode", rs.getString("dept_code"),
                                                "leader", leader == null ? null : String.valueOf(leader),
                                                "orderNum", rs.getInt("order_num"),
                                                "status", rs.getString("status"));
                                    });
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler oaOrgTreeQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("org.tree.query", "查询组织部门树",
                "查询当前租户组织部门树（按 parentId 组装 children；支持 rootId/parentId 指定子树、keyword 过滤；parentId 为 0/空的作根）",
                "组织", "READ", ORG_TREE_QUERY_SCHEMA, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    Long rootId = OaCapabilitySupport.longArg(args, "rootId", false);
                    if (rootId == null) {
                        rootId = OaCapabilitySupport.longArg(args, "parentId", false);
                    }
                    int limit = OaCapabilitySupport.limit(args, 20);
                    List<DeptNode> nodes = jdbc.query("SELECT dept_id, parent_id, dept_name, dept_code, leader, order_num, status "
                                    + "FROM sys_dept WHERE del_flag = '0' AND tenant_id = :t "
                                    + "AND (:kw = '' OR dept_name ILIKE :like OR COALESCE(dept_code, '') ILIKE :like) "
                                    + "ORDER BY order_num ASC NULLS LAST, dept_id ASC",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%"), (rs, i) -> {
                                        Object parent = rs.getObject("parent_id");
                                        Object leader = rs.getObject("leader");
                                        return new DeptNode(rs.getLong("dept_id"),
                                                parent == null ? null : rs.getLong("parent_id"),
                                                OaCapabilitySupport.mapOf(
                                                        "deptId", String.valueOf(rs.getLong("dept_id")),
                                                        "parentId", parent == null ? null : String.valueOf(parent),
                                                        "deptName", rs.getString("dept_name"),
                                                        "deptCode", rs.getString("dept_code"),
                                                        "leader", leader == null ? null : String.valueOf(leader),
                                                        "orderNum", rs.getInt("order_num"),
                                                        "status", rs.getString("status")));
                                    });
                    Map<Long, DeptNode> byId = new LinkedHashMap<>();
                    for (DeptNode n : nodes) {
                        byId.put(n.id, n);
                    }
                    List<DeptNode> roots = new ArrayList<>();
                    for (DeptNode n : byId.values()) {
                        DeptNode parent = (n.parentId == null || n.parentId == n.id) ? null : byId.get(n.parentId);
                        if (parent != null) {
                            parent.children.add(n);
                        } else {
                            roots.add(n);
                        }
                    }
                    if (rootId != null) {
                        DeptNode target = byId.get(rootId);
                        if (target == null) {
                            return OaCapabilitySupport.result("items", List.of());
                        }
                        roots = new ArrayList<>();
                        roots.add(target);
                    }
                    Set<Long> seen = new HashSet<>();
                    int[] remaining = {limit};
                    List<Map<String, Object>> items = new ArrayList<>();
                    for (DeptNode root : roots) {
                        if (remaining[0] <= 0) {
                            break;
                        }
                        if (!seen.add(root.id)) {
                            continue;
                        }
                        items.add(toTreeNode(root, seen, remaining));
                    }
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("count", limit - remaining[0]);
                    out.put("items", items);
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler oaOrgPositionQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("org.position.query", "查询岗位",
                "查询当前租户岗位列表（支持关键词/岗位ID/部门/状态过滤，返回岗位ID、部门、编码、名称、类别、状态、排序）",
                "组织", "READ", ORG_POSITION_QUERY_SCHEMA, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    Long postId = OaCapabilitySupport.longArg(args, "postId", false);
                    Long deptId = OaCapabilitySupport.longArg(args, "deptId", false);
                    String status = OaCapabilitySupport.str(args, "status", false, 4);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT post_id, dept_id, post_code, post_name, post_category, status, post_sort "
                                    + "FROM sys_post WHERE tenant_id = :t "
                                    + "AND (:kw = '' OR post_name ILIKE :like OR COALESCE(post_code, '') ILIKE :like) "
                                    + "AND (CAST(:postId AS BIGINT) IS NULL OR post_id = :postId) "
                                    + "AND (CAST(:deptId AS BIGINT) IS NULL OR dept_id = :deptId) "
                                    + "AND (:status = '' OR status = :status) "
                                    + "ORDER BY post_sort ASC, post_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%")
                                    .addValue("postId", postId).addValue("deptId", deptId)
                                    .addValue("status", status).addValue("lim", limit), (rs, i) -> {
                                        Object dept = rs.getObject("dept_id");
                                        return OaCapabilitySupport.mapOf(
                                                "postId", String.valueOf(rs.getLong("post_id")),
                                                "deptId", dept == null ? null : String.valueOf(dept),
                                                "postCode", rs.getString("post_code"),
                                                "postName", rs.getString("post_name"),
                                                "postCategory", rs.getString("post_category"),
                                                "status", rs.getString("status"),
                                                "postSort", rs.getInt("post_sort"));
                                    });
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler oaOrgRoleQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("org.role.query", "查询角色",
                "查询当前租户角色列表（支持关键词/角色ID/权限字符/状态过滤，返回角色ID、名称、权限字符、排序、数据范围、状态、备注）",
                "组织", "READ", ORG_ROLE_QUERY_SCHEMA, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    Long roleId = OaCapabilitySupport.longArg(args, "roleId", false);
                    String roleKey = OaCapabilitySupport.str(args, "roleKey", false, 100);
                    String status = OaCapabilitySupport.str(args, "status", false, 4);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT role_id, role_name, role_key, role_sort, data_scope, status, remark "
                                    + "FROM sys_role WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "AND (:kw = '' OR role_name ILIKE :like OR role_key ILIKE :like) "
                                    + "AND (CAST(:roleId AS BIGINT) IS NULL OR role_id = :roleId) "
                                    + "AND (:roleKey = '' OR role_key ILIKE :likeKey) "
                                    + "AND (:status = '' OR status = :status) "
                                    + "ORDER BY role_sort ASC, role_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%")
                                    .addValue("roleId", roleId).addValue("roleKey", roleKey)
                                    .addValue("likeKey", "%" + roleKey + "%")
                                    .addValue("status", status).addValue("lim", limit), (rs, i) ->
                                        OaCapabilitySupport.mapOf(
                                                "roleId", String.valueOf(rs.getLong("role_id")),
                                                "roleName", rs.getString("role_name"),
                                                "roleKey", rs.getString("role_key"),
                                                "roleSort", rs.getInt("role_sort"),
                                                "dataScope", rs.getString("data_scope"),
                                                "status", rs.getString("status"),
                                                "remark", rs.getString("remark")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler oaOrgUserQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("org.user.query", "查询用户",
                "查询当前租户用户列表（支持关键词/部门/用户ID/状态过滤，手机号脱敏返回用户ID、账号、姓名、部门、手机、状态、创建时间）",
                "组织", "READ", ORG_USER_QUERY_SCHEMA, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    Long deptId = OaCapabilitySupport.longArg(args, "deptId", false);
                    Long userId = OaCapabilitySupport.longArg(args, "userId", false);
                    String status = OaCapabilitySupport.str(args, "status", false, 4);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, d.dept_name, "
                                    + "u.phonenumber, u.status, u.create_time FROM sys_user u "
                                    + "LEFT JOIN sys_dept d ON d.dept_id = u.dept_id AND d.del_flag = '0' "
                                    + "AND d.tenant_id = u.tenant_id "
                                    + "WHERE u.del_flag = '0' AND u.tenant_id = :t "
                                    + "AND (:kw = '' OR u.user_name ILIKE :like OR u.nick_name ILIKE :like "
                                    + "OR COALESCE(u.phonenumber, '') ILIKE :like) "
                                    + "AND (CAST(:deptId AS BIGINT) IS NULL OR u.dept_id = :deptId) "
                                    + "AND (CAST(:userId AS BIGINT) IS NULL OR u.user_id = :userId) "
                                    + "AND (:status = '' OR u.status = :status) "
                                    + "ORDER BY u.user_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%")
                                    .addValue("deptId", deptId).addValue("userId", userId)
                                    .addValue("status", status).addValue("lim", limit), (rs, i) -> {
                                        Object dept = rs.getObject("dept_id");
                                        return OaCapabilitySupport.mapOf(
                                                "userId", String.valueOf(rs.getLong("user_id")),
                                                "userName", rs.getString("user_name"),
                                                "nickName", rs.getString("nick_name"),
                                                "deptId", dept == null ? null : String.valueOf(dept),
                                                "deptName", rs.getString("dept_name"),
                                                "phone", AiRules.maskSensitive(rs.getString("phonenumber")),
                                                "status", rs.getString("status"),
                                                "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time")));
                                    });
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler oaOrgUserRoleQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("org.user.role.query", "查询用户授权角色",
                "查询指定用户（缺省为当前员工）在当前租户下已授权的角色列表（角色ID、名称、权限字符、状态）",
                "组织", "READ", ORG_USER_ROLE_QUERY_SCHEMA, (ctx, args) -> {
                    Long uid = OaCapabilitySupport.longArg(args, "userId", false);
                    if (uid == null) {
                        uid = ctx.userId();
                    }
                    if (uid == null) {
                        throw new IllegalArgumentException("userId 不能为空（且当前无登录员工身份）");
                    }
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT r.role_id, r.role_name, r.role_key, r.status "
                                    + "FROM sys_user_role ur "
                                    + "JOIN sys_role r ON r.role_id = ur.role_id AND r.tenant_id = :t "
                                    + "AND COALESCE(r.del_flag, '0') = '0' "
                                    + "JOIN sys_user u ON u.user_id = ur.user_id AND u.tenant_id = :t "
                                    + "AND u.del_flag = '0' "
                                    + "WHERE ur.user_id = :uid ORDER BY r.role_sort ASC, r.role_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("uid", uid).addValue("lim", limit),
                            (rs, i) -> OaCapabilitySupport.mapOf(
                                    "roleId", String.valueOf(rs.getLong("role_id")),
                                    "roleName", rs.getString("role_name"),
                                    "roleKey", rs.getString("role_key"),
                                    "status", rs.getString("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    // ---------------- write capabilities (gateway passthrough) ----------------

    @Bean
    WaCapabilityHandler oaOrgDeptCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.dept.create", "新增部门",
                "在当前租户新增部门（写操作，经 Action 网关审计；需 system:dept:add 权限）",
                "组织", "WRITE", ORG_DEPT_CREATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.dept.create"));
    }

    @Bean
    WaCapabilityHandler oaOrgDeptUpdate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.dept.update", "修改部门",
                "修改当前租户部门信息（写操作，经 Action 网关审计；需 system:dept:edit 权限）",
                "组织", "WRITE", ORG_DEPT_UPDATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.dept.update"));
    }

    @Bean
    WaCapabilityHandler oaOrgDeptDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.dept.delete", "删除部门",
                "删除部门（高风险管理动作，agent_allowed=false：Agent 调用会被网关拒绝并原样返回）",
                "组织", "WRITE", ORG_DEPT_DELETE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.dept.delete"));
    }

    @Bean
    WaCapabilityHandler oaOrgPositionCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.position.create", "新增岗位",
                "在当前租户新增岗位（写操作，经 Action 网关审计；需 system:post:add 权限）",
                "组织", "WRITE", ORG_POSITION_CREATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.position.create"));
    }

    @Bean
    WaCapabilityHandler oaOrgPositionUpdate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.position.update", "修改岗位",
                "修改当前租户岗位信息（写操作，经 Action 网关审计；需 system:post:edit 权限）",
                "组织", "WRITE", ORG_POSITION_UPDATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.position.update"));
    }

    @Bean
    WaCapabilityHandler oaOrgPositionDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.position.delete", "删除岗位",
                "删除岗位（高风险管理动作，agent_allowed=false：Agent 调用会被网关拒绝并原样返回）",
                "组织", "WRITE", ORG_POSITION_DELETE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.position.delete"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.create", "新增角色",
                "在当前租户新增角色并关联菜单（写操作，经 Action 网关审计；需 system:role:add 权限）",
                "组织", "WRITE", ORG_ROLE_CREATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.create"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleUpdate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.update", "修改角色",
                "修改当前租户角色并按菜单组重建授权（写操作，经 Action 网关审计；需 system:role:edit 权限）",
                "组织", "WRITE", ORG_ROLE_UPDATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.update"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.delete", "删除角色",
                "删除角色（高风险管理动作，agent_allowed=false：Agent 调用会被网关拒绝并原样返回）",
                "组织", "WRITE", ORG_ROLE_DELETE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.delete"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleStatus(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.status", "启停角色",
                "修改角色状态（0正常/1停用；写操作，经 Action 网关审计）",
                "组织", "WRITE", ORG_ROLE_STATUS_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.status"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleDataScope(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.data-scope", "配置角色数据权限",
                "保存角色数据范围与自定数据权限部门（写操作，经 Action 网关审计；需 system:role:edit 权限）",
                "组织", "WRITE", ORG_ROLE_DATA_SCOPE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.data-scope"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleAuthUserGrant(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.auth-user.grant", "角色授权用户",
                "为角色批量授权用户（写操作，经 Action 网关审计；需 system:role:edit 权限）",
                "组织", "WRITE", ORG_ROLE_AUTH_GRANT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.auth-user.grant"));
    }

    @Bean
    WaCapabilityHandler oaOrgRoleAuthUserRevoke(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.role.auth-user.revoke", "取消角色用户授权",
                "批量取消角色的用户授权（写操作，经 Action 网关审计；需 system:role:edit 权限）",
                "组织", "WRITE", ORG_ROLE_AUTH_REVOKE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.role.auth-user.revoke"));
    }

    @Bean
    WaCapabilityHandler oaOrgUserCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.user.create", "新增用户",
                "在当前租户新增系统用户（写操作，经 Action 网关审计；需 system:user:add 权限且受租户用户名额约束）",
                "组织", "WRITE", ORG_USER_CREATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.user.create"));
    }

    @Bean
    WaCapabilityHandler oaOrgUserUpdate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.user.update", "修改用户",
                "修改当前租户用户信息（写操作，经 Action 网关审计；需 system:user:edit 权限）",
                "组织", "WRITE", ORG_USER_UPDATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.user.update"));
    }

    @Bean
    WaCapabilityHandler oaOrgUserDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.user.delete", "删除用户",
                "删除用户（高风险管理动作，agent_allowed=false：Agent 调用会被网关拒绝并原样返回）",
                "组织", "WRITE", ORG_USER_DELETE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.user.delete"));
    }

    @Bean
    WaCapabilityHandler oaOrgUserStatus(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.user.status", "启停用户",
                "修改用户状态（0正常/1停用；写操作，经 Action 网关审计）",
                "组织", "WRITE", ORG_USER_STATUS_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.user.status"));
    }

    @Bean
    WaCapabilityHandler oaOrgUserResetPassword(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.user.reset-password", "重置用户密码",
                "重置指定用户密码（写操作，经 Action 网关审计；需 system:user:resetPwd 权限）",
                "组织", "WRITE", ORG_USER_RESET_PWD_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.user.reset-password"));
    }

    @Bean
    WaCapabilityHandler oaOrgUserRoleGrant(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("org.user.role.grant", "用户授权角色",
                "为用户覆盖授权角色（写操作，经 Action 网关审计；需 system:user:edit 权限）",
                "组织", "WRITE", ORG_USER_ROLE_GRANT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "org.user.role.grant"));
    }

    // ---------------- tree node ----------------

    private static final class DeptNode {
        final long id;
        final Long parentId;
        final Map<String, Object> data;
        final List<DeptNode> children = new ArrayList<>();

        DeptNode(long id, Long parentId, Map<String, Object> data) {
            this.id = id;
            this.parentId = parentId;
            this.data = data;
        }
    }

    private static Map<String, Object> toTreeNode(DeptNode node, Set<Long> seen, int[] remaining) {
        remaining[0]--;
        Map<String, Object> out = new LinkedHashMap<>(node.data);
        List<Map<String, Object>> children = new ArrayList<>();
        for (DeptNode child : node.children) {
            if (remaining[0] <= 0) {
                break;
            }
            if (!seen.add(child.id)) {
                continue;
            }
            children.add(toTreeNode(child, seen, remaining));
        }
        out.put("children", children);
        return out;
    }
}
