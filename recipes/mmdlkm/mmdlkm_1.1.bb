#********************************************************************************#
# This BitBake recipe is added as an additional build path for the Tech module,  #
# enabling compilation through the Makefile/Kbuild workflow.                     #
#                                                                                #
# It is fully independent of the Bazel build system and is intended only for     #
# Makefile/Kbuild-based builds. Existing Bazel builds remain unchanged and are   #
# not affected by this recipe.                                                   #
#********************************************************************************#

DESCRIPTION = "QTI mm drivers"
LICENSE = "GPL-2.0-only"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/\
${LICENSE};md5=801f80980d171dd6425610833a22dbe6"

inherit linux-kernel-base deploy module

PACKAGE_ARCH = "${MACHINE_ARCH}"

PR = "r0"

COMPATIBLE_MACHINE = "pebble"

DEPENDS += " virtual/kernel virtual/kernel-toolchain-native linux-msm-headers synx-kernel-header"

SRCREV = "${AUTOREV}"

FILESEXTRAPATHS:prepend := "${WORKSPACE}:"
SRC_URI     =  "file://display/vendor/qcom/opensource/mm-drivers/"

S = "${WORKDIR}/display/vendor/qcom/opensource/mm-drivers"

PROVIDES = "kernel-module-mmdlkm"

# ============ Build parameters ============
EXTRA_OEMAKE:append = " M=${S}"
EXTRA_OEMAKE:append = " TARGET_SUPPORT=${BASEMACHINE}"
EXTRA_OEMAKE:append = " KCPPFLAGS='-I${STAGING_INCDIR} -I${STAGING_INCDIR}/soc-repo -I${STAGING_INCDIR}/soc-repo/uapi'"

# ============ Toolchain configuration ============
KERNEL_CC = "${STAGING_BINDIR_NATIVE}/clang/bin/clang \
             -target ${TARGET_ARCH}${TARGET_VENDOR}-${TARGET_OS}"
KERNEL_LD = "${STAGING_BINDIR_NATIVE}/clang/bin/ld.lld"
KERNEL_AR = "${STAGING_BINDIR_NATIVE}/clang/bin/llvm-ar"
KERNEL_OBJCOPY = "${STAGING_BINDIR_NATIVE}/clang/bin/llvm-objcopy"
KERNEL_STRIP = "${STAGING_BINDIR_NATIVE}/clang/bin/llvm-strip"
MAKE_TARGETS = "modules"

SOCINCLUDE = "-I${STAGING_INCDIR}/soc-repo"
EXTRA_OEMAKE:append = " SOCINCLUDE='${SOCINCLUDE}'"

do_configure[noexec] = "1"

do_install() {
    install -d ${D}${includedir}/hw_fence
    cp -rf ${S}/hw_fence/include/* ${D}${includedir}/hw_fence/

    install -d ${D}${includedir}/sync_fence
    cp -rf ${S}/sync_fence/include/* ${D}${includedir}/sync_fence/

    install -d ${D}${includedir}/msm_ext_display
    cp -rf ${S}/msm_ext_display/include/* ${D}${includedir}/msm_ext_display/

    install -d ${D}${includedir}/hfi_core
    cp -rf ${S}/hfi_core/inc/* ${D}${includedir}/hfi_core/

    install -d ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    if [ -f ${B}/hw_fence/msm_hw_fence.ko ]; then
        install -m 0644 ${B}/hw_fence/msm_hw_fence.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    fi

    if [ -f ${B}/hfi_core/msm_hfi_core.ko ]; then
        install -m 0644 ${B}/hfi_core/msm_hfi_core.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    fi

    if [ -f ${B}/sync_fence/sync_fence.ko ]; then
        install -m 0644 ${B}/sync_fence/sync_fence.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    fi

    if [ -f ${B}/msm_ext_display/msm_ext_display.ko ]; then
        install -m 0644 ${B}/msm_ext_display/msm_ext_display.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    fi

    install -m 0755 ${WORKDIR}/display/vendor/qcom/opensource/mm-drivers/Module.symvers -D ${D}${includedir}/kernel-module-${BPN}/Module.symvers
}

do_deploy() {
# Deploy unstripped kernel modules into ${DEPLOYDIR}/kernel_modules for debugging purposes
    install -d ${DEPLOYDIR}/kernel_modules
    for kmod in $(find ${D} -name "*.ko") ; do
        install -m 0644 $kmod ${DEPLOYDIR}/kernel_modules
    done
}

addtask deploy after do_install

FILES:${PN} += "${sysconfdir}/*"