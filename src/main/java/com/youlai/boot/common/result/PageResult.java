package com.youlai.boot.common.result;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页响应结构体
 *
 * @author Ray.Hao
 * @since 2022/2/18
 */
@Data
public class PageResult<T> implements Serializable {

    @Schema(description = "业务码，00000 表示成功", example = "00000")
    private String code;

    @Schema(description = "提示信息", example = "成功")
    private String msg;

    @Schema(description = "分页数据")
    private PageData<T> data;

    /**
     * 构建分页结果（MyBatis-Plus {@link IPage}）
     */
    public static <T> PageResult<T> success(IPage<T> page) {
        PageResult<T> result = new PageResult<>();
        result.setCode(ResultCode.SUCCESS.getCode());
        result.setMsg(ResultCode.SUCCESS.getMsg());

        List<T> records =
                (page == null || page.getRecords() == null)
                        ? Collections.emptyList()
                        : page.getRecords();
        PageData<T> pageData = new PageData<>();
        pageData.setList(records);
        pageData.setTotal(page != null ? page.getTotal() : 0L);
        result.setData(pageData);

        return result;
    }

    /**
     * 构建列表结果（无分页）
     */
    public static <T> PageResult<T> success(List<T> list) {
        PageResult<T> result = new PageResult<>();
        result.setCode(ResultCode.SUCCESS.getCode());
        result.setMsg(ResultCode.SUCCESS.getMsg());
        PageData<T> pageData = new PageData<>();
        pageData.setList(list != null ? list : Collections.emptyList());
        pageData.setTotal(0L);
        result.setData(pageData);
        return result;
    }

    @Data
    public static class PageData<T> {

        @Schema(description = "数据列表")
        private List<T> list;

        @Schema(description = "总记录数", example = "0")
        private long total;
    }

}
