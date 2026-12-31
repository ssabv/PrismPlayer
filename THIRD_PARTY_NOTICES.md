# 第三方组件与素材

下表据版本目录和本地 Maven POM 整理，仅列直接依赖与测试工具。POM 声明不能替代原生二进制、传递依赖和实际构建选项的独立检查。

|组件|版本|上游许可声明|
|---|---|---|
|junit:junit|4.13.2|[Eclipse Public License 1.0](http://www.eclipse.org/legal/epl-v10.html)|
|androidx.core:core-ktx|1.17.0|查阅上游声明|
|androidx.lifecycle:lifecycle-runtime-ktx|2.10.0|查阅上游声明|
|androidx.lifecycle:lifecycle-runtime-compose|2.10.0|查阅上游声明|
|androidx.activity:activity-compose|1.12.4|查阅上游声明|
|androidx.appcompat:appcompat|1.7.1|查阅上游声明|
|androidx.compose:compose-bom|2026.02.00|查阅上游声明|
|io.github.kyant0:backdrop|1.0.6|[The Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|dev.jdtech.mpv:libmpv|1.0.0|[MIT license](https://github.com/jarnedemeulemeester/libmpv-android/blob/main/LICENSE)|
|androidx.media3:media3-exoplayer|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|androidx.media3:media3-exoplayer-hls|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|androidx.media3:media3-exoplayer-dash|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|androidx.media3:media3-datasource-okhttp|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|androidx.media3:media3-common|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|androidx.media3:media3-ui|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|androidx.media3:media3-effect|1.9.5|[The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt)|
|io.github.peerless2012:ass-media|0.5.1|[MIT License](https://www.mit-license.org)|
|org.jellyfin.media3:media3-ffmpeg-decoder|1.9.0+1|[GNU General Public License v3.0](https://www.gnu.org/licenses/gpl-3.0.txt)|
|com.squareup.okhttp3:okhttp|4.12.0|查阅上游声明|
|org.jetbrains.kotlinx:kotlinx-coroutines-android|1.10.2|查阅上游声明|
|io.coil-kt:coil-compose|2.7.0|[The Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt)|
|io.coil-kt:coil-svg|2.7.0|[The Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt)|

## 其他组件

- [Anime4K](https://github.com/bloc97/Anime4K) 着色器保留原始文件头。CNN 和 Clamp 文件含 MIT 声明，AutoDownscalePre 文件含 Unlicense 声明。
- [Gradle Wrapper](https://github.com/gradle/gradle) 采用 Apache-2.0。Compose 组件版本由 BOM 统一管理。
- 发布二进制前，核对 [mpv](https://github.com/mpv-player/mpv/blob/master/Copyright)、[FFmpeg](https://ffmpeg.org/legal.html)、[libass](https://github.com/libass/libass) 实际链接库、源码版本、构建脚本及再分发条件，提供对应源码与必要声明。
- 公开候选包采用文字评分和徽章。项目未取得任何第三方品牌的背书。
