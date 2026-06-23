#********************************************************************************#
# This BitBake recipe is added as an additional build path for the Tech module,  #
# enabling compilation through the Makefile/Kbuild workflow.                     #
#                                                                                #
# It is fully independent of the Bazel build system and is intended only for     #
# Makefile/Kbuild-based builds. Existing Bazel builds remain unchanged and are   #
# not affected by this recipe.                                                   #
#********************************************************************************#

DESCRIPTION = "QTI Display drivers"
LICENSE = "GPL-2.0-only"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/\
${LICENSE};md5=801f80980d171dd6425610833a22dbe6"

inherit linux-kernel-base deploy module

COMPATIBLE_MACHINE = "pebble"
PACKAGE_ARCH = "${MACHINE_ARCH}"

PR = "r0"

DEPENDS += "virtual/kernel displaydlkm-headers kernel-module-mmdlkm kernel-module-mmrm-kernel \
           kernel-module-synx-kernel synx-kernel-header virtual/kernel-toolchain-native \
           linux-msm-headers"

do_configure[depends] += "virtual/kernel:do_shared_workdir"

FILESEXTRAPATHS:prepend := "${WORKSPACE}:"
SRC_URI    =  "file://display/vendor/qcom/opensource/display-drivers/"
SRC_URI    +=  "file://start_display_le"
SRC_URI    +=  "file://display@.service"
SRC_URI    +=  "file://display_load.conf"
KERNEL_VERSION = "${@get_kernelversion_file("${STAGING_KERNEL_BUILDDIR}")}"

S = "${WORKDIR}/display/vendor/qcom/opensource/display-drivers"

EXTRA_OEMAKE:append = " M=${S}"
EXTRA_OEMAKE:append = " TARGET_SUPPORT=${BASEMACHINE}"
EXTRA_OEMAKE:append = " KCPPFLAGS='-I${STAGING_INCDIR} \
                        -I${STAGING_INCDIR}/soc-repo -I${STAGING_INCDIR}/soc-repo/uapi \
                        -I${STAGING_INCDIR}/hw_fence -I${STAGING_INCDIR}/msm_ext_display \
                        -I${STAGING_INCDIR}/sync_fence -I${STAGING_INCDIR}/hfi_core'"

EXTRA_OEMAKE:append = " \
    ROOTDIR=${WORKDIR}/ \
    MODULE_DRM_MSM=m \
    MODULE_DRM_LT9611UXD=m \
    MODULE_SYNX=y \
    CONFIG_DRM_MSM_DP_HFI=y \
    CONFIG_THERMAL_OF=y \
"

EXTRA_OEMAKE:append = " \
    EXTRA_CFLAGS+=' -DCONFIG_DRM_MSM_DP_HFI=1 -DCONFIG_THERMAL_OF=1' \
"

KERNEL_CC = "${STAGING_BINDIR_NATIVE}/clang/bin/clang \
             -target ${TARGET_ARCH}${TARGET_VENDOR}-${TARGET_OS}"
KERNEL_LD = "${STAGING_BINDIR_NATIVE}/clang/bin/ld.lld"
KERNEL_AR = "${STAGING_BINDIR_NATIVE}/clang/bin/llvm-ar"
KERNEL_OBJCOPY = "${STAGING_BINDIR_NATIVE}/clang/bin/llvm-objcopy"
KERNEL_STRIP = "${STAGING_BINDIR_NATIVE}/clang/bin/llvm-strip"
MAKE_TARGETS = "modules"

SOCINCLUDE = "-I${STAGING_INCDIR}/soc-repo"
EXTRA_OEMAKE:append = " SOCINCLUDE='${SOCINCLUDE}'"

do_configure() {
    sed -i \
        -e '/^export CONFIG_DRM_MSM=y/s/^/#/' \
        -e '/^export CONFIG_DISPLAY_BUILD=m/s/^/#/' \
        -e '/^export CONFIG_SMMU_PROXY=y/s/^/#/' \
        ${S}/config/gki_artdisp.conf

    sed -i \
        -e '/^#define CONFIG_SMMU_PROXY 1/s/^/\/\//' \
        ${S}/config/gki_artdispconf.h
}

do_install() {
    install -d ${D}${sbindir}/initscripts
    install -m 755 ${WORKDIR}/start_display_le ${D}${sbindir}/initscripts
    install -d ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0644 ${B}/msm/msm_drm.ko -D ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0644 ${WORKDIR}/display@.service -D ${D}${systemd_unitdir}/system/display@.service
    install -m 0644 ${WORKDIR}/display_load.conf -D ${D}${sysconfdir}/modules-load.d/display_load.conf
}

do_deploy() {
    install -d ${DEPLOYDIR}/kernel_modules
    cp -rp ${B}/msm/msm_drm.ko ${DEPLOYDIR}/kernel_modules
}

addtask do_deploy after do_install

FILES:${PN} += "${sysconfdir}/*"
FILES:${PN} += "/usr/sbin/initscripts/start_display_le"
FILES:${PN} += "${systemd_unitdir}/system/display@.service"