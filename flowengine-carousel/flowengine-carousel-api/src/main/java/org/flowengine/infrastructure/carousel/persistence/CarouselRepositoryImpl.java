package org.flowengine.infrastructure.carousel.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.carousel.entity.Carousel;
import org.flowengine.domain.model.carousel.entity.CarouselImage;
import org.flowengine.domain.model.carousel.repository.CarouselRepository;
import org.flowengine.infrastructure.carousel.mapper.CarouselImageMapper;
import org.flowengine.infrastructure.carousel.mapper.CarouselMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 20260328-陈伟华-轮播图仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class CarouselRepositoryImpl implements CarouselRepository {

    private final CarouselMapper carouselMapper;
    private final CarouselImageMapper carouselImageMapper;

    @Override
    public Carousel save(Carousel carousel) {
        carouselMapper.insert(carousel);
        return carousel;
    }

    @Override
    public Optional<Carousel> findById(Long id) {
        Carousel carousel = carouselMapper.selectById(id);
        return Optional.ofNullable(carousel);
    }

    @Override
    public List<Carousel> findAll(Carousel query) {
        return carouselMapper.findListWithImageCount(query);
    }

    @Override
    public List<Carousel> findListWithImageCount(Carousel query) {
        return carouselMapper.findListWithImageCount(query);
    }

    @Override
    public Carousel update(Carousel carousel) {
        carouselMapper.updateById(carousel);
        return carousel;
    }

    @Override
    public boolean deleteById(Long id) {
        // 先确认主记录存在，避免 MyBatis-Plus 对不存在 ID 返回 0 时接口仍误报删除成功。
        if (carouselMapper.selectById(id) == null) {
            return false;
        }
        // 主子表均采用逻辑删除；先隐藏子项，再隐藏主记录，事务异常时由应用服务整体回滚。
        carouselImageMapper.delete(new LambdaQueryWrapper<CarouselImage>().eq(CarouselImage::getCarouselId, id));
        return carouselMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByIds(Long[] ids) {
        for (Long id : ids) {
            deleteById(id);
        }
        return true;
    }

    @Override
    public int updateStatus(Long id, Integer status) {
        Carousel carousel = new Carousel();
        carousel.setId(id);
        carousel.setStatus(status);
        return carouselMapper.updateById(carousel);
    }

    @Override
    public Optional<Carousel> findByName(String name) {
        Carousel query = new Carousel();
        query.setName(name);
        List<Carousel> list = carouselMapper.findListWithImageCount(query);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public CarouselImage saveImage(CarouselImage image) {
        carouselImageMapper.insert(image);
        return image;
    }

    @Override
    public Optional<CarouselImage> findImageById(Long id) {
        CarouselImage image = carouselImageMapper.selectById(id);
        return Optional.ofNullable(image);
    }

    @Override
    public List<CarouselImage> findImagesByCarouselId(Long carouselId) {
        return carouselImageMapper.findByCarouselId(carouselId);
    }

    @Override
    public CarouselImage updateImage(CarouselImage image) {
        carouselImageMapper.updateById(image);
        return image;
    }

    @Override
    public boolean deleteImageById(Long id) {
        // 返回实际受影响行数，让控制器能区分“删除成功”和“图片不存在”。
        return carouselImageMapper.deleteById(id) > 0;
    }

    @Override
    public int countImagesByCarouselId(Long carouselId) {
        return carouselImageMapper.countByCarouselId(carouselId);
    }
}
