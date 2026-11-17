package org.flowengine.hr.domain.core.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.projection.HrPostView;

import java.util.List;

/**
 * 员工/部门/岗位只读投影仓储端口。
 * 20261117-chenweihua：员工主数据真源是 sys_user（不建第二份员工表），跨表 join 走
 * infrastructure 的 @Select 注解 Mapper；应用层只注入本端口，不出现任何 *Mapper 字段。
 * 员工写路径不在本端口 —— 转发 ISysUserService，投影只读。
 */
public interface HrEmployeeProjectionRepository {

    /**
     * 员工花名册分页：keyword 对 姓名/账号/工号 模糊，deptId/status 精确；
     * 只查未删除用户，按 user_id 升序稳定排序。
     */
    PageResult<HrEmployeeView> selectEmployeePage(int pageNum, int pageSize, String keyword, Long deptId, String status);

    /** 员工档案详情（join 扩展表/部门/主岗位），不存在返回 null；otherPostIds 由调用方另行填充 */
    HrEmployeeView selectEmployeeByUserId(Long userId);

    /** 员工全部岗位 id（sys_user_post，按 post_id 升序；首个为主岗位） */
    List<Long> selectPostIdsByUserId(Long userId);

    /** 当年工号最大值（前缀+4 位，长度 8 口径；无匹配返回 null）—— T6 工号生成器取号基数 */
    String selectMaxEmployeeNoByPrefix(String prefix);

    /** 工号是否已被未删除用户占用（T6 工号唯一校验，服务层收敛，库无唯一索引） */
    boolean existsEmployeeNo(String employeeNo);

    /** 部门列表（只查未删除，keyword 对部门名称模糊，status 精确；按 parent_id/order_num 排序） */
    List<HrDeptView> selectDeptList(String keyword, String status);

    /** 岗位列表（sys_post 无 del_flag 列，keyword 对名称/编码模糊，status 精确；按 post_sort 排序） */
    List<HrPostView> selectPostList(String keyword, String status);
}