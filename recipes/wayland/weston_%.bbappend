SUMMARY = "Weston, a Wayland compositor"
DESCRIPTION = "Weston is the reference implementation of a Wayland compositor"
HOMEPAGE = "https://git.codelinaro.org/"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://COPYING;md5=d79ee9e66bb0f95d3386a7acae780b70"

FILESEXTRAPATHS:prepend := "${WORKSPACE}/display/:"
FILESEXTRAPATHS:prepend := "${THISDIR}/weston-launch:"
FILESEXTRAPATHS:prepend := "${THISDIR}/files:"
FILESPATH =+ "${WORKSPACE}:"
SRC_URI   = " file://weston-kalama.ini \
              file://display/vendor/qcom/opensource/display/weston/"
SRC_URI  += " file://0001-fix-gbm-buffer-callback-abi.patch \
             file://0002-include-string-header.patch \
             file://0003-remove-unused-backtrace-handler.patch \
             file://0005-weston-wrynose-api-compatibility-clean.patch \
             file://0006-weston-sdm-interface-declarations.patch"

# Keep the standard Weston assets because this bbappend replaces the base
# recipe's SRC_URI with the Qualcomm display source tree.
SRC_URI += " file://weston.desktop file://weston.png \
             file://xwayland.weston-start file://systemd-notify.weston-start"

S = "${UNPACKDIR}/display/vendor/qcom/opensource/display/weston"

inherit meson pkgconfig useradd distro_features_check
DEPENDS = "libxkbcommon gdk-pixbuf pixman cairo glib-2.0 binder"
DEPENDS += "wayland wayland-protocols libinput adreno gbm pango wayland-native"
DEPENDS += "libsync display-hal-linux display-commonsys"

EXTRA_OEMESON += "-Ddeprecated-wl-shell=true"
EXTRA_OEMESON += "-Dbackend-default=auto -Dbackend-rdp=false -Dpipewire=false"
EXTRA_OEMESON += "-Dlauncher-logind=false"
EXTRA_OEMESON += "-Dcolor-management-colord=false"
# Wrynose's Weston recipe no longer exposes the upstream `tests` Meson
# option, so remove the base recipe's stale setting for this display source.
EXTRA_OEMESON:remove = "-Dtests=false"

# The display source is based on Weston 10 and uses different option names
# from the Wrynose Weston 15 recipe.  Override the base PACKAGECONFIG
# mappings so Meson receives only options declared by the display source.
PACKAGECONFIG[pipewire] = "-Dpipewire=true,-Dpipewire=false,pipewire,pipewire"
PACKAGECONFIG[screenshare] = "-Dscreenshare=true,-Dscreenshare=false"
PACKAGECONFIG[shell-fullscreen] = "-Dshell-fullscreen=true,-Dshell-fullscreen=false"
PACKAGECONFIG[vaapi] = "-Dbackend-drm-screencast-vaapi=true,-Dbackend-drm-screencast-vaapi=false,libva"
PACKAGECONFIG[perfetto] = ",,"
PACKAGECONFIG[vnc] = ",,"
PACKAGECONFIG[vulkan] = ",,"
PACKAGECONFIG[shell-lua] = ",,"

RRECOMMENDS:${PN} = "weston-launch liberation-fonts"

REQUIRED_DISTRO_FEATURES:remove = "opengl"
REQUIRED_DISTRO_FEATURES:remove = "pam"

PACKAGECONFIG ??= ""
PACKAGECONFIG[sdm] = "-Dbackend-sdm=true,-Dbackend-sdm=false"
PACKAGECONFIG[disablepowerkey] = "-Ddisable-power-key=true,-Ddisable-power-key=false"

LDFLAGS  += "-lcutils -ldrmutils -ldisplaydebug -lglib-2.0 -lgbmutils -lutils -lbinder"

CXXFLAGS += "-I${STAGING_INCDIR}/sdm"
CXXFLAGS += "-I${STAGING_INCDIR}/display/display"
CXXFLAGS += "-I${WORKSPACE}/display/vendor/qcom/opensource/commonsys-intf/display/include"
PACKAGECONFIG:append:kalama = "sdm egl shell-desktop disablepowerkey screenshare \
                               shell-fullscreen shell-ivi image-jpeg"
# Build the Weston demo clients (weston-flower, weston-smoke, simple-egl, ...)
# so they can be shown from the desktop launcher.  "clients" is not in the
# default PACKAGECONFIG here (needs the 'wayland' distro feature), so add it.
# NOTE: the display source carries Weston-10 client utilities which were once
# incompatible with Wrynose's Weston-15 protocol headers.  If the build fails,
# drop "clients" from the line below.
PACKAGECONFIG:append:kalama = " clients"
# Only build the simple clients that compile against Weston-15 headers
# (simple-gbmbuf and the Qualcomm qti-extn-test client do not).
SIMPLECLIENTS = "egl,shm"

do_install:append:kalama() {
    install -m 0644 ${UNPACKDIR}/weston-kalama.ini -D ${D}${sysconfdir}/xdg/weston/weston.ini
}

FILES:${PN} += "${bindir}/*"
FILES:${PN} += " ${libdir}/*.so"
# The Qualcomm display source is based on Weston 10 and keeps its
# compositor modules under libweston-10 even when built by the Wrynose
# Weston 15 recipe.  Ship those modules with the libweston package.
FILES:libweston-${WESTON_MAJOR_VERSION} += "${libdir}/libweston-10/*.so"
FILES:${PN} += "${sysconfdir}/xdg/weston/weston.ini"
