#!/usr/bin/env bash
# Elden Desktop 一键安装 / 授权脚本
# 用法：
#   ./install.sh          普通安装（默认桌面 + 悬浮球 + 默认电话应用，锁任务为“屏幕固定”级）
#   ./install.sh --kiosk  额外把本应用设为「设备所有者」，锁任务才真正锁死（谨慎，不可逆）
set -u

PKG=com.elden.desktop
DIR="$(cd "$(dirname "$0")" && pwd)"
APK="$DIR/EldenDesktop.apk"
ADB=${ADB:-adb}

[ -f "$APK" ] || { echo "找不到 $APK"; exit 1; }

echo "== 1/6 安装 APK =="
$ADB install -r -g "$APK" || exit 1

echo "== 2/6 授权 =="
$ADB shell appops set $PKG SYSTEM_ALERT_WINDOW allow
$ADB shell pm grant $PKG android.permission.READ_CONTACTS 2>/dev/null
$ADB shell pm grant $PKG android.permission.CALL_PHONE 2>/dev/null
$ADB shell pm grant $PKG android.permission.READ_PHONE_STATE 2>/dev/null
$ADB shell pm grant $PKG android.permission.ANSWER_PHONE_CALLS 2>/dev/null
$ADB shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
$ADB shell pm grant $PKG android.permission.SEND_SMS 2>/dev/null
$ADB shell pm grant $PKG android.permission.RECEIVE_SMS 2>/dev/null
$ADB shell pm grant $PKG android.permission.RECORD_AUDIO 2>/dev/null

echo "== 3/6 设为默认桌面 =="
$ADB shell cmd package set-home-activity $PKG/.HomeActivity

echo "== 4/6 关闭全屏提示 + 电池白名单 =="
$ADB shell settings put secure immersive_mode_confirmations confirmed
$ADB shell dumpsys deviceidle whitelist +$PKG >/dev/null 2>&1

echo "== 5/6 设为默认电话应用 =="
$ADB shell cmd role add-role-holder android.app.role.DIALER $PKG >/dev/null 2>&1 && \
  echo "   已设置（若通话界面仍是系统样式，请到 设置→应用→默认应用→电话 里手动选择 Elden Desktop）" || \
  echo "   自动设置失败：请到 设置→应用→默认应用→电话 手动选择 Elden Desktop"

if [ "${1:-}" = "--kiosk" ]; then
  echo "== 6/6 设备所有者（锁任务模式）=="
  echo "   注意：设为设备所有者后，卸载前必须先恢复出厂设置。"
  read -r -p "   确认继续？(y/N) " ans
  if [ "$ans" = "y" ]; then
    $ADB shell dpm set-device-owner $PKG/.AdminReceiver
    echo "   设好后打开桌面 → 长按时间 1.5 秒 → 设置 → 锁定到本桌面"
  fi
else
  echo "== 6/6 跳过设备所有者（需要时重跑：./install.sh --kiosk）=="
fi

echo
echo "完成。启动：$ADB shell am start -n $PKG/.HomeActivity"
echo "家属入口：长按首页大时间 1.5 秒 → 输入确认 → 设置"

# 覆盖安装后系统的 InCallService 绑定会失效，通话界面会退回 ColorOS 自带的。
# 重启一次可恢复（也可以用 adb reboot 让手机自己重启）。
echo "重启手机以让通话界面生效（可选，但推荐）"
adb reboot || true
