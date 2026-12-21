package com.youlai.boot.auth.password.enums;

/**
 * 验证码类型
 *
 * @author Ray.Hao
 * @since 2.5.1
 */
public enum CaptchaTypeEnum {

    /** 现代彩字验证码 */
    MODERN,

    /** 圆圈干扰验证码 */
    CIRCLE,

    /** Gif 动画验证码 */
    GIF,

    /** 干扰线验证码 */
    LINE,

    /** 扭曲干扰验证码 */
    SHEAR
}
