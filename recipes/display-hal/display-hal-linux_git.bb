inherit autotools pkgconfig

PACKAGE_ARCH = "${MACHINE_ARCH}"

DESCRIPTION = "display Library"
LICENSE = "BSD-3-Clause"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/\
${LICENSE};md5=550794465ba0ec5312d6919e203a55f9"

PR = "r8"

FILESPATH   =+ "${WORKSPACE}:"
SRC_URI     =  "file://display/hardware/qcom/display"
SRC_URI    +=  "file://0001-generic-payload-include-stdint.patch"

S = "${UNPACKDIR}/display/hardware/qcom/display"

DEPENDS += "virtual/kernel libdrm binder displaydlkm"
DEPENDS += "libhardware linux-msm-headers display-commonsys libcutils"

LDFLAGS += "-llog -lutils -lcutils"

PACKAGECONFIG[drm] = ",, libdrm, libdrm"
PACKAGECONFIG[gbm] = ",, gbm, gbm"
PACKAGECONFIG[adreno] = ",, adreno, adreno"

PACKAGECONFIG ?= "gbm \
                 adreno \
                 ${@bb.utils.contains('COMBINED_FEATURES', 'drm', 'drm', '', d)} \
                 "
EXTRA_OECONF += " --with-sanitized-headers=${STAGING_INCDIR}/linux-msm/usr/include"

# The legacy display HAL Autotools build obtains libdrm include flags from
# pkg-config as an absolute sysroot path.  GCC 15 diagnoses that path as
# poison-system-directories even though it points into the recipe sysroot.
# The imported HAL also contains existing printf-format mismatches; keep
# those warnings visible without allowing them to stop this compatibility
# build.
CXXFLAGS:append = " -Wno-poison-system-directories -Wno-error=poison-system-directories -Wno-format -Wno-error=format -Wno-error=format-security -include stdint.h"
CPPFLAGS:append = " -isystem ${STAGING_INCDIR}/libdrm"

do_configure:append() {
    # pkg-config supplies both host-style and sysroot-style -I flags for
    # libdrm.  GCC 15 rejects those absolute -I forms during cross-builds;
    # use the equivalent system include form instead.
    find ${B} -type f -name Makefile -exec sed -i \
        -e 's#-I/usr/include/libdrm##g' \
        -e 's#-I${STAGING_INCDIR}/libdrm##g' \
        -e 's#-I[^ ]*includedir}/libdrm##g' \
        -e 's#-I\${includedir}/libdrm##g' {} +
}

do_install:append:kalama() {
  install -d ${D}/vendor/etc/
  install -m 0755 ${S}/config/clstc_config_library.xml ${D}/vendor/etc/
  install -m 0755 ${S}/config/snapdragon_color_libs_config.xml ${D}/vendor/etc/
}

CPPFLAGS += "-I${S}/libdebug"
CPPFLAGS += "-I${S}/libdrmutils"
CPPFLAGS += "-DTRUSTED_VM"
CPPFLAGS += "-fno-operator-names"

FILES:${PN} += "/vendor/etc/*"

SOLIBS = ".so"
FILES_SOLIBSDEV = ""
