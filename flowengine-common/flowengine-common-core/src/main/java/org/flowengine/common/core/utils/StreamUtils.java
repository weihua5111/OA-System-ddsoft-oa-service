package org.flowengine.common.core.utils;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;

/**
 * Stream工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class StreamUtils {

    /**
     * 将集合转换为字符串（带映射函数）
     */
    public static <T> String join(Collection<T> collection, Function<T, String> mapper, String separator) {
        if (CollUtil.isEmpty(collection)) {
            return "";
        }
        return collection.stream().map(mapper).collect(Collectors.joining(separator));
    }

    /**
     * 将集合转换为字符串
     */
    public static <T> String join(Collection<T> collection, String separator) {
        if (CollUtil.isEmpty(collection)) {
            return "";
        }
        return collection.stream().map(Object::toString).collect(Collectors.joining(separator));
    }

    /**
     * 将集合转换为字符串
     */
    public static <T> String join(Collection<T> collection, char separator) {
        if (CollUtil.isEmpty(collection)) {
            return "";
        }
        return collection.stream().map(Object::toString).collect(Collectors.joining(String.valueOf(separator)));
    }

    /**
     * 将数组转换为字符串
     */
    public static String join(Object[] array, String separator) {
        if (array == null || array.length == 0) {
            return "";
        }
        return Arrays.stream(array).map(Object::toString).collect(Collectors.joining(separator));
    }

    /**
     * 将数组转换为字符串
     */
    public static String join(Object[] array, char separator) {
        if (array == null || array.length == 0) {
            return "";
        }
        return Arrays.stream(array).map(Object::toString).collect(Collectors.joining(String.valueOf(separator)));
    }

    /**
     * 将集合转换为字符串（带映射函数）
     */
    public static <T, R> String join(Collection<T> collection, String separator, java.util.function.Function<T, R> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return "";
        }
        return collection.stream().map(mapper).map(Object::toString).collect(Collectors.joining(separator));
    }

    /**
     * 将Set转换为字符串
     */
    public static <T> String join(Set<T> set, String separator) {
        if (set == null || set.isEmpty()) {
            return "";
        }
        return set.stream().map(Object::toString).collect(Collectors.joining(separator));
    }

    /**
     * 过滤集合
     */
    public static <T> List<T> filter(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().filter(predicate).collect(Collectors.toList());
    }

    /**
     * 映射集合
     */
    public static <T, R> List<R> map(Collection<T> collection, java.util.function.Function<T, R> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().map(mapper).collect(Collectors.toList());
    }

    /**
     * 映射集合（去重）
     */
    public static <T, R> List<R> mapDistinct(Collection<T> collection, java.util.function.Function<T, R> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().map(mapper).distinct().collect(Collectors.toList());
    }

    /**
     * 排序集合
     */
    public static <T> List<T> sorted(Collection<T> collection, Comparator<T> comparator) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().sorted(comparator).collect(Collectors.toList());
    }

    /**
     * 排序集合（自然顺序）
     */
    public static <T extends Comparable<? super T>> List<T> sorted(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().sorted().collect(Collectors.toList());
    }

    /**
     * 获取第一个元素
     */
    public static <T> T findFirst(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return null;
        }
        return collection.stream().findFirst().orElse(null);
    }

    /**
     * 获取符合条件的第一个元素
     */
    public static <T> T findFirst(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return null;
        }
        return collection.stream().filter(predicate).findFirst().orElse(null);
    }

    /**
     * 获取符合条件的任意元素（短路，不保证顺序）
     */
    public static <T> java.util.Optional<T> findAny(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return java.util.Optional.empty();
        }
        return collection.stream().filter(predicate).findAny();
    }

    /**
     * 判断是否存在符合条件的元素
     */
    public static <T> boolean exists(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return false;
        }
        return collection.stream().anyMatch(predicate);
    }

    /**
     * 判断所有元素是否符合条件
     */
    public static <T> boolean allMatch(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return false;
        }
        return collection.stream().allMatch(predicate);
    }

    /**
     * 判断所有元素是否都不符合条件
     */
    public static <T> boolean noneMatch(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return true;
        }
        return collection.stream().noneMatch(predicate);
    }

    /**
     * 分组
     */
    public static <T, K> Map<K, List<T>> groupBy(Collection<T> collection, java.util.function.Function<T, K> classifier) {
        if (CollUtil.isEmpty(collection)) {
            return new HashMap<>();
        }
        return collection.stream().collect(Collectors.groupingBy(classifier));
    }

    /**
     * 分组（带去重）
     */
    public static <T, K> Map<K, Set<T>> groupByDistinct(Collection<T> collection, java.util.function.Function<T, K> classifier) {
        if (CollUtil.isEmpty(collection)) {
            return new HashMap<>();
        }
        return collection.stream().collect(Collectors.groupingBy(classifier, Collectors.toSet()));
    }

    /**
     * 统计数量
     */
    public static <T> long count(Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (CollUtil.isEmpty(collection)) {
            return 0;
        }
        return collection.stream().filter(predicate).count();
    }

    /**
     * 求和
     */
    public static <T> int sumInt(Collection<T> collection, java.util.function.ToIntFunction<T> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return 0;
        }
        return collection.stream().mapToInt(mapper).sum();
    }

    /**
     * 求和
     */
    public static <T> long sumLong(Collection<T> collection, ToLongFunction<T> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return 0;
        }
        return collection.stream().mapToLong(mapper).sum();
    }

    /**
     * 求和
     */
    public static <T> double sumDouble(Collection<T> collection, ToDoubleFunction<T> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return 0;
        }
        return collection.stream().mapToDouble(mapper).sum();
    }

    /**
     * 最大值
     */
    public static <T, R extends Comparable<? super R>> R max(Collection<T> collection, Function<T, R> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return null;
        }
        return collection.stream().map(mapper).filter(ObjectUtil::isNotNull).max(Comparable::compareTo).orElse(null);
    }

    /**
     * 最小值
     */
    public static <T, R extends Comparable<? super R>> R min(Collection<T> collection, Function<T, R> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return null;
        }
        return collection.stream().map(mapper).filter(ObjectUtil::isNotNull).min(Comparable::compareTo).orElse(null);
    }

    /**
     * 平均值
     */
    public static <T> double averageInt(Collection<T> collection, ToIntFunction<T> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return 0;
        }
        return collection.stream().mapToInt(mapper).average().orElse(0);
    }

    /**
     * 转换为Set
     */
    public static <T> Set<T> toSet(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new HashSet<>();
        }
        return collection.stream().collect(Collectors.toSet());
    }

    /**
     * 转换为Set（带映射函数）
     */
    public static <T, K> Set<K> toSet(Collection<T> collection, Function<T, K> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return new HashSet<>();
        }
        return collection.stream().map(mapper).collect(Collectors.toSet());
    }

    /**
     * 转换为LinkedSet
     */
    public static <T> LinkedHashSet<T> toLinkedSet(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new LinkedHashSet<>();
        }
        return collection.stream().collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * 转换为List
     */
    public static <T> List<T> toList(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().collect(Collectors.toList());
    }

    /**
     * 转换为List
     */
    public static <T, R> List<R> toList(Collection<T> collection, java.util.function.Function<T, R> mapper) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return collection.stream().map(mapper).collect(Collectors.toList());
    }

    /**
     * 转换为ArrayList
     */
    public static <T> ArrayList<T> toArrayList(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return new ArrayList<>(collection);
    }

    /**
     * 转换为LinkedList
     */
    public static <T> LinkedList<T> toLinkedList(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new LinkedList<>();
        }
        return collection.stream().collect(Collectors.toCollection(LinkedList::new));
    }

    /**
     * 分页
     */
    public static <T> List<T> page(Collection<T> collection, int pageNum, int pageSize) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        int start = (pageNum - 1) * pageSize;
        int end = start + pageSize;
        if (start >= collection.size()) {
            return new ArrayList<>();
        }
        return collection.stream().skip(start).limit(pageSize).collect(Collectors.toList());
    }

    /**
     * 去重
     */
    public static <T> List<T> distinct(Collection<T> collection) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        return new ArrayList<>(new LinkedHashSet<>(collection));
    }

    /**
     * 去重（指定key）
     */
    public static <T, R> List<T> distinct(Collection<T> collection, Function<T, R> keyExtractor) {
        if (CollUtil.isEmpty(collection)) {
            return new ArrayList<>();
        }
        Map<R, T> map = new LinkedHashMap<>();
        collection.forEach(item -> {
            R key = keyExtractor.apply(item);
            map.putIfAbsent(key, item);
        });
        return new ArrayList<>(map.values());
    }

    /**
     * 转换为Set（带映射函数）
     */
    public static <T, K> Set<K> toSetWithMapper(Collection<T> collection, Function<T, K> keyExtractor) {
        if (CollUtil.isEmpty(collection)) {
            return new HashSet<>();
        }
        return collection.stream().map(keyExtractor).collect(Collectors.toSet());
    }

    /**
     * 转换为Map
     */
    public static <T, K> Map<K, T> toMap(Collection<T> collection, Function<T, K> keyExtractor) {
        if (CollUtil.isEmpty(collection)) {
            return new HashMap<>();
        }
        return collection.stream().collect(Collectors.toMap(keyExtractor, Function.identity(), (a, b) -> a));
    }

    /**
     * 转换为Map（带值映射）
     */
    public static <T, K, V> Map<K, V> toMap(Collection<T> collection, Function<T, K> keyExtractor, Function<T, V> valueExtractor) {
        if (CollUtil.isEmpty(collection)) {
            return new HashMap<>();
        }
        return collection.stream().collect(Collectors.toMap(keyExtractor, valueExtractor, (a, b) -> a));
    }

    /**
     * 按指定字段分组
     */
    public static <T, K> Map<K, List<T>> groupByKey(Collection<T> collection, Function<T, K> keyExtractor) {
        if (CollUtil.isEmpty(collection)) {
            return new HashMap<>();
        }
        return collection.stream().collect(Collectors.groupingBy(keyExtractor));
    }

    /**
     * 按两个字段嵌套分组
     */
    public static <T, K1, K2> Map<K1, Map<K2, List<T>>> groupBy2Key(Collection<T> collection,
                                                                   Function<T, K1> key1Extractor,
                                                                   Function<T, K2> key2Extractor) {
        if (CollUtil.isEmpty(collection)) {
            return new HashMap<>();
        }
        return collection.stream().collect(Collectors.groupingBy(key1Extractor, Collectors.groupingBy(key2Extractor)));
    }

}
