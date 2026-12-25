package com.ricardo.dastan.book3d
/**
 * Filament 真 3D 书籍渲染模块接入结构（第一阶段仅接口，未接入 Filament）。
 * 接入步骤（下一阶段）：
 * 1. book3d/build.gradle 加 com.google.android.filament:filament-android 依赖；
 * 2. 用 SurfaceView + Engine/Renderer/Scene 建场景，书籍用 Box 网格（封面/书脊/书页三材质）；
 * 3. 手势旋转映射到 TransformManager 的四元数，惯性在帧回调里衰减；
 * 4. 实现本接口后，书架页把 Compose Canvas 原型替换为 Filament 视图。
 * 注意：不要用普通图片旋转冒充真 3D；当前首页是明确标注的交互原型。
 */
interface FilamentBookRenderer {
    fun setCover(title: String, author: String, coverColorArgb: Long)
    fun onDrag(deltaX: Float, deltaY: Float)
    fun onRelease(velocityX: Float, velocityY: Float)
    fun onTap()
}
/** 占位实现：仅记录状态，不渲染。真实现接入 Filament 后替换。 */
class StubFilamentBookRenderer : FilamentBookRenderer {
    var rotationY = 0f; var rotationX = 0f
    override fun setCover(title: String, author: String, coverColorArgb: Long) {}
    override fun onDrag(deltaX: Float, deltaY: Float) { rotationY += deltaX; rotationX += deltaY }
    override fun onRelease(velocityX: Float, velocityY: Float) {}
    override fun onTap() {}
}
