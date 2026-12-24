package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface PromptSkillActionPort {
    Map<String,Object> register(Map<String,Object> body); Map<String,Object> submitEval(String code,String version,Double score);
    Map<String,Object> approve(String code,String version); Map<String,Object> gray(String code,String version,Integer percent);
    Map<String,Object> rollback(String code,String toVersion); Map<String,Object> resolve(String code,String bucketKey);
    List<Map<String,Object>> versions(String code);
}
