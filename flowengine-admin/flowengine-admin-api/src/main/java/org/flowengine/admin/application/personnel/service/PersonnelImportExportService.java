package org.flowengine.admin.application.personnel.service;

import org.flowengine.admin.web.personnel.dto.EmployeeImportDTO;
import org.flowengine.admin.web.personnel.dto.ImportResultDTO;

/**
 * 人员导入导出服务接口
 *
 * @author 陈伟华
 */
public interface PersonnelImportExportService {

    /**
     * 解析导入Excel文件
     */
    EmployeeImportDTO parseImportExcel(byte[] fileData);

    /**
     * 执行批量导入
     */
    ImportResultDTO executeImport(EmployeeImportDTO importDTO);

    /**
     * 生成导入模板Excel
     */
    byte[] generateImportTemplate();

    /**
     * 导出员工数据为Excel
     */
    byte[] exportEmployeeExcel(EmployeeImportDTO.EmployeeImportItem[] items);

    /**
     * 解析工资导入Excel文件
     */
    byte[] parseWageImportExcel(byte[] fileData);

    /**
     * 生成工资导入模板Excel
     */
    byte[] generateWageImportTemplate();

    /**
     * 导出工资数据为Excel
     */
    byte[] exportWageExcel(String wageId);
}
