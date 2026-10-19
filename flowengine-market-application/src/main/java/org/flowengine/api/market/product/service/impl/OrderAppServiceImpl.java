package org.flowengine.api.market.product.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.entity.OaProductOrder;
import org.flowengine.api.market.product.dto.*;
import org.flowengine.market.admin.mapper.OaProductOrderMapper;
import org.flowengine.api.market.product.service.IOrderAppService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 订单应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderAppServiceImpl implements IOrderAppService {

    private final OaProductOrderMapper orderMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public OrderListResp listOrders(OrderQueryDTO query) {
        log.info("查询订单列表: pageNum={}, pageSize={}", query.getPageNum(), query.getPageSize());

        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : DEFAULT_PAGE_SIZE;

        Page<OaProductOrder> page = new Page<>(pageNum, pageSize);

        OaProductOrder queryEntity = new OaProductOrder();
        BeanUtil.copyProperties(query, queryEntity);

        // 非管理员仅可见本人订单（买家ID/创建人ID 与当前登录人一致）
        if (!LoginHelper.isSuperAdmin()) {
            String currentLoginId = StpUtil.getLoginIdAsString();
            queryEntity.setBuyerId(currentLoginId);
        }

        List<OaProductOrder> orderList = orderMapper.selectOrderPage(page, queryEntity);

        if (!LoginHelper.isSuperAdmin()) {
            String currentLoginId = StpUtil.getLoginIdAsString();
            orderList = orderList.stream()
                    .filter(o -> currentLoginId.equals(o.getBuyerId()) || currentLoginId.equals(o.getCreateById()))
                    .collect(Collectors.toList());
        }

        List<OrderDTO> dtoList = orderList.stream()
                .map(this::toOrderDTO)
                .collect(Collectors.toList());

        OrderListResp resp = new OrderListResp();
        resp.setPageNum(pageNum);
        resp.setPageSize(pageSize);
        resp.setTotal((long) orderList.size());
        resp.setList(dtoList);

        return resp;
    }

    @Override
    public OrderDTO getOrderDetail(String id) {
        log.info("获取订单详情: id={}", id);

        OaProductOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        checkOrderOwner(order);

        OrderDTO detail = toOrderDTO(order);
        detail.setCreateTime(order.getCreateTime() != null ? order.getCreateTime().format(DATE_FORMATTER) : null);
        detail.setUpdateTime(order.getUpdateTime() != null ? order.getUpdateTime().format(DATE_FORMATTER) : null);
        detail.setPayTime(order.getPayTime() != null ? order.getPayTime().format(DATE_FORMATTER) : null);

        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payOrder(OrderPayDTO dto) {
        log.info("支付订单: orderId={}, payMethod={}", dto.getOrderId(), dto.getPayMethod());

        OaProductOrder order = orderMapper.selectById(dto.getOrderId());
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        checkOrderOwner(order);

        if (order.getStatus() != 0) {
            throw new ServiceException("订单状态不允许支付，当前状态：" + getOrderStatusName(order.getStatus()));
        }

        LocalDateTime now = LocalDateTime.now();
        String transactionId = IdUtil.getSnowflakeNextIdStr();

        orderMapper.updatePayStatus(
                dto.getOrderId(),
                1,
                1,
                now,
                dto.getPayMethod(),
                transactionId,
                "system",
                now
        );

        log.info("支付成功: orderId={}, transactionId={}", dto.getOrderId(), transactionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refundOrder(OrderRefundDTO dto) {
        log.info("退款订单: orderId={}, refundAmount={}, refundReason={}",
                dto.getOrderId(), dto.getRefundAmount(), dto.getRefundReason());

        OaProductOrder order = orderMapper.selectById(dto.getOrderId());
        if (order == null) {
            throw new ServiceException("订单不存在");
        }

        if (order.getStatus() != 1 && order.getStatus() != 2) {
            throw new ServiceException("订单状态不允许退款，当前状态：" + getOrderStatusName(order.getStatus()));
        }

        LocalDateTime now = LocalDateTime.now();

        orderMapper.updateRefundStatus(
                dto.getOrderId(),
                dto.getRefundType() == 2 ? 3 : 2,
                4,
                dto.getRefundAmount(),
                dto.getRefundReason(),
                now,
                "system",
                now
        );

        log.info("退款成功: orderId={}, refundAmount={}", dto.getOrderId(), dto.getRefundAmount());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void writeoffOrder(OrderWriteoffDTO dto) {
        // 20261019-安全整改：移除本行与下方「核销成功」处的 verifyCode 日志输出。
        // 核销码与短信验证码同属「临时凭据」——它就是 selectByVerifyCode 的查询键，
        // 谁拿到它就能替订单持有人完成核销。原写法在状态校验【之前】就打印了完整核销码，
        // 因此连已核销/核销失败的码也会留在日志里，暴露窗口远大于实际可用期。
        // 有日志读权限的人（运维、日志平台、备份文件）都能捞到尚未使用的核销码直接核销订单。
        // 排障需要的关联信息已由 orderId 提供，核销码本身只作为查询条件使用，不落日志。
        log.info("核销订单: orderId={}", dto.getOrderId());

        OaProductOrder order = orderMapper.selectByVerifyCode(dto.getVerifyCode());
        if (order == null) {
            throw new ServiceException("核销码不存在");
        }

        if (!order.getId().equals(dto.getOrderId())) {
            throw new ServiceException("订单ID与核销码不匹配");
        }

        if (order.getStatus() != 1) {
            throw new ServiceException("订单状态不允许核销，当前状态：" + getOrderStatusName(order.getStatus()));
        }

        LocalDateTime now = LocalDateTime.now();

        orderMapper.updateWriteoffStatus(
                dto.getOrderId(),
                2,
                now,
                "system",
                "system",
                now
        );

        log.info("核销成功: orderId={}", dto.getOrderId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(String id, String reason) {
        log.info("取消订单: orderId={}, reason={}", id, reason);

        OaProductOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        checkOrderOwner(order);

        if (order.getStatus() != 0) {
            throw new ServiceException("订单状态不允许取消，当前状态：" + getOrderStatusName(order.getStatus()));
        }

        LocalDateTime now = LocalDateTime.now();

        orderMapper.updateOrderStatus(
                id,
                3,
                "system",
                now
        );

        log.info("取消订单成功: orderId={}", id);
    }

    @Override
    public void exportOrders(OrderQueryDTO query, HttpServletResponse response) {
        log.info("导出订单: query={}", query);

        OaProductOrder queryEntity = new OaProductOrder();
        BeanUtil.copyProperties(query, queryEntity);
        List<OaProductOrder> orderList = orderMapper.selectForExport(queryEntity);

        List<OrderExcelVO> exportData = orderList.stream()
                .map(this::toOrderExcelVO)
                .collect(Collectors.toList());

        try {
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            String fileName = URLEncoder.encode("订单导出_" + LocalDateTime.now().format(DATE_FORMATTER), StandardCharsets.UTF_8).replaceAll("\\+", "%20");
            response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

            EasyExcel.write(response.getOutputStream(), OrderExcelVO.class)
                    .sheet("订单列表")
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .doWrite(exportData);
        } catch (IOException e) {
            log.error("导出订单失败", e);
            throw new ServiceException("导出订单失败");
        }
    }

    @Override
    public OrderStatisticsDTO getOrderStatistics(String startDate, String endDate) {
        log.info("获取订单统计: startDate={}, endDate={}", startDate, endDate);

        OrderStatisticsDTO stat = new OrderStatisticsDTO();
        stat.setStartDate(startDate);
        stat.setEndDate(endDate);

        stat.setTotalOrders((int) orderMapper.countTotal());
        stat.setTotalAmount(orderMapper.sumTotalAmount());

        stat.setPendingPaymentOrders((int) orderMapper.countPendingPayment());
        stat.setPendingPaymentAmount(orderMapper.sumPendingPaymentAmount());

        stat.setPaidOrders((int) orderMapper.countPaid());
        stat.setPaidAmount(orderMapper.sumPaidAmount());

        stat.setCompletedOrders((int) orderMapper.countCompleted());
        stat.setCompletedAmount(orderMapper.sumCompletedAmount());

        stat.setCancelledOrders((int) orderMapper.countCancelled());
        stat.setCancelledAmount(orderMapper.sumCancelledAmount());

        stat.setRefundedOrders((int) orderMapper.countRefunded());
        stat.setRefundedAmount(orderMapper.sumRefundedAmount());

        stat.setTodayOrders((int) orderMapper.countTodayOrders());
        stat.setTodayAmount(orderMapper.sumTodayAmount());

        long totalOrders = orderMapper.countTotal();
        long paidOrders = orderMapper.countPaid();
        if (totalOrders > 0) {
            stat.setConversionRate(BigDecimal.valueOf(paidOrders)
                    .divide(BigDecimal.valueOf(totalOrders), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .doubleValue());
        } else {
            stat.setConversionRate(0.0);
        }

        if (totalOrders > 0) {
            stat.setAvgOrderAmount(stat.getTotalAmount().divide(BigDecimal.valueOf(totalOrders), 2, RoundingMode.HALF_UP));
        } else {
            stat.setAvgOrderAmount(BigDecimal.ZERO);
        }

        return stat;
    }

    @Override
    public List<DictDTO> getStatusDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("待支付");
        item1.setValue("0");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("已支付");
        item2.setValue("1");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("已完成");
        item3.setValue("2");
        dict.add(item3);

        DictDTO item4 = new DictDTO();
        item4.setLabel("已取消");
        item4.setValue("3");
        dict.add(item4);

        DictDTO item5 = new DictDTO();
        item5.setLabel("已退款");
        item5.setValue("4");
        dict.add(item5);

        return dict;
    }

    @Override
    public List<DictDTO> getPayStatusDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("未支付");
        item1.setValue("0");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("已支付");
        item2.setValue("1");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("已退款");
        item3.setValue("2");
        dict.add(item3);

        DictDTO item4 = new DictDTO();
        item4.setLabel("部分退款");
        item4.setValue("3");
        dict.add(item4);

        return dict;
    }

    @Override
    public List<DictDTO> getPayMethodDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("微信支付");
        item1.setValue("1");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("支付宝");
        item2.setValue("2");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("银行卡");
        item3.setValue("3");
        dict.add(item3);

        DictDTO item4 = new DictDTO();
        item4.setLabel("余额");
        item4.setValue("4");
        dict.add(item4);

        DictDTO item5 = new DictDTO();
        item5.setLabel("线下转账");
        item5.setValue("5");
        dict.add(item5);

        return dict;
    }

    /**
     * 订单归属校验：超级管理员放行；普通用户仅可操作本人订单（买家ID或创建人ID匹配当前登录人）
     */
    private void checkOrderOwner(OaProductOrder order) {
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        String currentLoginId = StpUtil.getLoginIdAsString();
        if (currentLoginId.equals(order.getBuyerId()) || currentLoginId.equals(order.getCreateById())) {
            return;
        }
        throw new ServiceException("无权操作他人订单");
    }

    private OrderDTO toOrderDTO(OaProductOrder order) {
        if (order == null) {
            return null;
        }
        OrderDTO dto = new OrderDTO();
        BeanUtil.copyProperties(order, dto);
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setProductId(order.getProductId());
        dto.setProductName(order.getProductName());
        dto.setProductImage(order.getProductImage());
        dto.setPriceId(order.getPriceId());
        dto.setPriceName(order.getPriceName());
        dto.setQuantity(order.getQuantity());
        dto.setUnitPrice(order.getUnitPrice());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setDiscountAmount(order.getDiscountAmount());
        dto.setPayAmount(order.getPayAmount());
        dto.setOrderStatus(order.getStatus());
        dto.setPayStatus(order.getPayStatus());
        dto.setPayMethod(order.getPayMethod());
        dto.setPayTime(order.getPayTime() != null ? order.getPayTime().format(DATE_FORMATTER) : null);
        dto.setBuyerId(order.getBuyerId());
        dto.setBuyerName(order.getBuyerName());
        dto.setBuyerPhone(order.getBuyerPhone());
        dto.setBuyerAddress(order.getBuyerAddress());
        dto.setVerifyCode(order.getVerifyCode());
        dto.setWriteoffTime(order.getWriteoffTime() != null ? order.getWriteoffTime().format(DATE_FORMATTER) : null);
        dto.setWriteoffBy(order.getWriteoffBy());
        dto.setRemark(order.getRemark());
        dto.setSource(order.getSource());
        dto.setOrderType(order.getOrderType());
        dto.setCreateBy(order.getCreateBy());
        dto.setCreateTime(order.getCreateTime() != null ? order.getCreateTime().format(DATE_FORMATTER) : null);
        dto.setUpdateBy(order.getUpdateBy());
        dto.setUpdateTime(order.getUpdateTime() != null ? order.getUpdateTime().format(DATE_FORMATTER) : null);
        return dto;
    }

    private OrderExcelVO toOrderExcelVO(OaProductOrder order) {
        OrderExcelVO vo = new OrderExcelVO();
        vo.setOrderNo(order.getOrderNo());
        vo.setProductName(order.getProductName());
        vo.setProductImage(order.getProductImage());
        vo.setPriceName(order.getPriceName());
        vo.setQuantity(order.getQuantity());
        vo.setUnitPrice(order.getUnitPrice());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setDiscountAmount(order.getDiscountAmount());
        vo.setPayAmount(order.getPayAmount());
        vo.setOrderStatus(getOrderStatusName(order.getStatus()));
        vo.setPayStatus(getPayStatusName(order.getPayStatus()));
        vo.setPayMethod(getPayMethodName(order.getPayMethod()));
        vo.setPayTime(order.getPayTime() != null ? order.getPayTime().format(DATE_FORMATTER) : "");
        vo.setBuyerId(order.getBuyerId());
        vo.setBuyerName(order.getBuyerName());
        vo.setBuyerPhone(order.getBuyerPhone());
        vo.setBuyerAddress(order.getBuyerAddress());
        vo.setVerifyCode(order.getVerifyCode());
        vo.setWriteoffTime(order.getWriteoffTime() != null ? order.getWriteoffTime().format(DATE_FORMATTER) : "");
        vo.setWriteoffBy(order.getWriteoffBy());
        vo.setRemark(order.getRemark());
        vo.setSource(getSourceName(order.getSource()));
        vo.setOrderType(getOrderTypeName(order.getOrderType()));
        vo.setCreateTime(order.getCreateTime() != null ? order.getCreateTime().format(DATE_FORMATTER) : "");
        vo.setCreateBy(order.getCreateBy());
        return vo;
    }

    private String getOrderStatusName(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "待支付";
            case 1 -> "已支付";
            case 2 -> "已完成";
            case 3 -> "已取消";
            case 4 -> "已退款";
            default -> "未知";
        };
    }

    private String getPayStatusName(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "未支付";
            case 1 -> "已支付";
            case 2 -> "已退款";
            case 3 -> "部分退款";
            default -> "未知";
        };
    }

    private String getPayMethodName(Integer method) {
        if (method == null) return "";
        return switch (method) {
            case 1 -> "微信支付";
            case 2 -> "支付宝";
            case 3 -> "银行卡";
            case 4 -> "余额";
            case 5 -> "线下转账";
            default -> "未知";
        };
    }

    private String getSourceName(Integer source) {
        if (source == null) return "";
        return switch (source) {
            case 1 -> "APP";
            case 2 -> "H5";
            case 3 -> "小程序";
            case 4 -> "网页";
            default -> "未知";
        };
    }

    private String getOrderTypeName(Integer type) {
        if (type == null) return "";
        return switch (type) {
            case 1 -> "普通订单";
            case 2 -> "预售订单";
            case 3 -> "团购订单";
            default -> "未知";
        };
    }
}
