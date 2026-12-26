package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.indicator.domain.calc.IndAnomalyDetector;
import org.flowengine.indicator.domain.model.IndAnomalyAlertRef;
import org.flowengine.indicator.domain.model.IndAnomalyDetectResult;
import org.flowengine.indicator.domain.model.IndAnomalySourceRow;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.repository.IndAnomalyRepository;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 指标异常检测与归因应用服务（对应 POST /api/analysis/anomaly）。
 * 只注入 Repository 端口（规范 §5.4，禁出现 *Mapper 字段）；
 * 空参给合理默认：全部在用指标、数据中最大年度、全年度、10% 偏差阈值。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndAnomalyService {

    private final IndIndicatorRepository indicatorRepository;
    private final IndAnomalyRepository anomalyRepository;

    /** 默认偏差率阈值（%） */
    public static final double DEFAULT_THRESHOLD = 10.0;
    private static final double MAX_THRESHOLD = 1000.0;

    public IndAnomalyDetectResult detect(String indicatorId, Integer statYear, Integer monthNo, Double threshold) {
        double effectiveThreshold = threshold == null ? DEFAULT_THRESHOLD : threshold;
        if (effectiveThreshold <= 0 || effectiveThreshold > MAX_THRESHOLD
            || Double.isNaN(effectiveThreshold) || Double.isInfinite(effectiveThreshold)) {
            throw new ServiceException("threshold 必须在 (0, 1000] 之间", 400);
        }
        if (monthNo != null && (monthNo < 1 || monthNo > 12)) {
            throw new ServiceException("monthNo 必须在 1~12 之间", 400);
        }
        if (statYear != null && (statYear < 1900 || statYear > 2999)) {
            throw new ServiceException("statYear 不在有效年份范围", 400);
        }

        Map<String, IndIndicator> indicators = new LinkedHashMap<>();
        if (StringUtils.isNotBlank(indicatorId)) {
            IndIndicator ind = indicatorRepository.findById(indicatorId);
            if (ind == null) {
                throw new ServiceException("指标不存在：" + indicatorId, 404);
            }
            indicators.put(ind.getId(), ind);
        } else {
            for (IndIndicator ind : indicatorRepository.findAll()) {
                indicators.put(ind.getId(), ind);
            }
        }

        int year = statYear != null ? statYear : anomalyRepository.maxStatYear();
        List<IndAnomalySourceRow> rows = anomalyRepository.findSeriesRows(indicators.keySet(), year);
        List<IndAnomalyAlertRef> alerts = anomalyRepository.findAlertResults(indicators.keySet(), year);

        IndAnomalyDetectResult result = IndAnomalyDetector.detect(
            rows, indicators, alerts, year, monthNo, effectiveThreshold);
        result.setIndicatorId(StringUtils.isNotBlank(indicatorId) ? indicatorId : null);
        return result;
    }
}
