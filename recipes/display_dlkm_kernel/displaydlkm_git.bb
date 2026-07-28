DESCRIPTION = "QTI Display drivers"
LICENSE = "GPL-2.0-only"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/\
${LICENSE};md5=801f80980d171dd6425610833a22dbe6"

inherit linux-kernel-base deploy

PACKAGE_ARCH = "${MACHINE_ARCH}"

PR = "r0"

do_compile[network] = "1"

# Base dependencies for non-DDK builds
DISPLAY_DLKM_DEPS = 'virtual/kernel displaydlkm-headers'

# Add mmrm and synx dependencies only for non-VM machines
DISPLAY_DLKM_DEPS:append = "${@'' if bb.utils.contains('MACHINE_FEATURES', 'qti-vm', True, False, d) \
                                   else ' mmdlkm mmrm-kernel synx-kernel synx-kernel-header'}"

# Add for DDK
DDK_BUILD ?= "false"
DEPENDS += "${@bb.utils.contains('DDK_BUILD', 'false', '${DISPLAY_DLKM_DEPS}', 'mmdlkm', d)}"
OVERRIDES:append = "${@':ddk_build' if d.getVar('DDK_BUILD') == 'true' else ''}"

do_configure[depends] += "virtual/kernel:do_shared_workdir"

FILESEXTRAPATHS:prepend := "${WORKSPACE}:"
SRC_URI    =  "file://display/vendor/qcom/opensource/display-drivers/"
SRC_URI    +=  "file://start_display_le"
SRC_URI    +=  "file://display@.service"
SRC_URI    +=  "file://display_load.conf"
SRC_URI    +=  "${@bb.utils.contains('MACHINE_FEATURES', 'qti-vm', '', \
                'file://display/vendor/qcom/opensource/mm-drivers/hw_fence/include \
                 file://display/vendor/qcom/opensource/mm-drivers/msm_ext_display/include \
                 file://display/vendor/qcom/opensource/mm-drivers/sync_fence/include \
                 file://display/vendor/qcom/opensource/mm-drivers/hfi_core/inc', d)}"
KERNEL_VERSION = "${@get_kernelversion_file("${STAGING_KERNEL_BUILDDIR}")}"

S = "${WORKDIR}/display/vendor/qcom/opensource/display-drivers"

EXT_MODULES = "${@os.path.relpath("${S}","${KERNEL_PLATFORM_PATH}")}"
EXTRA_OEMAKE += "TARGET_SUPPORT=${BASEMACHINE}"

do_configure() {
	cp -f ${B}/Makefile.am ${B}/Makefile
	if ${@bb.utils.contains_any("BASEMACHINE", ["sun"], "true", "false", d)}; then
		sed -i '/CONFIG_HDCP_QSEECOM/d' ${B}/config/gki_sundisp.conf
		sed -i '/CONFIG_SMMU_PROXY/d' ${B}/config/gki_sundisp.conf
		sed -i '/CONFIG_DRM_MSM_HDMI/d' ${B}/config/gki_sundisp.conf
		sed -i '/CONFIG_HDCP_QSEECOM/d' ${B}/config/gki_sundispconf.h
		sed -i '/CONFIG_SMMU_PROXY/d' ${B}/config/gki_sundispconf.h
		sed -i '/CONFIG_DRM_MSM_HDMI/d' ${B}/config/gki_sundispconf.h
	fi

	if ${@bb.utils.contains_any("BASEMACHINE", ["kera"], "true", "false", d)}; then
		sed -i '/CONFIG_HDCP_QSEECOM/d' ${B}/config/gki_sundisp.conf
		sed -i '/CONFIG_SMMU_PROXY/d' ${B}/config/gki_sundisp.conf
		sed -i '/CONFIG_HDCP_QSEECOM/d' ${B}/config/gki_sundispconf.h
		sed -i '/CONFIG_SMMU_PROXY/d' ${B}/config/gki_sundispconf.h
	fi

        if ${@bb.utils.contains("BASEMACHINE", "alor", "true", "false", d)}; then
                sed -i '/CONFIG_HDCP_QSEECOM/d' ${B}/targets/canoe.bzl
                sed -i '/CONFIG_SMMU_PROXY/d' ${B}/targets/canoe.bzl
                sed -i '/CONFIG_MSM_SDE_ROTATOR/d' ${B}/targets/canoe.bzl
                sed -i '/CONFIG_MSM_SDE_ROTATOR_EVTLOG_DEBUG/d' ${B}/targets/canoe.bzl
                sed -i '/CONFIG_DRM_MSM_DP_HFI/d' ${B}/targets/canoe.bzl
        fi

        if ${@bb.utils.contains("BASEMACHINE", "pebble", "true", "false", d)}; then
                sed -i '/CONFIG_HDCP_QSEECOM/d' ${B}/targets/art.bzl
                sed -i '/CONFIG_SMMU_PROXY/d' ${B}/targets/art.bzl
        fi
}

do_compile() {
    cd ${KERNEL_PLATFORM_PATH}

    KBUILD_EXTRA_SYMBOLS=""
    if ${@bb.utils.contains('MACHINE_FEATURES', 'qti-vm', 'false', 'true', d)}; then
        KBUILD_EXTRA_SYMBOLS+=" ${STAGING_DIR_HOST}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}/mm-drivers/Module.symvers"
        KBUILD_EXTRA_SYMBOLS+=" ${STAGING_DIR_HOST}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}/mmrm-kernel/Module.symvers"
        KBUILD_EXTRA_SYMBOLS+=" ${STAGING_DIR_HOST}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}/synx-kernel/Module.symvers"
    fi


    ENABLE_BUILD_PATH=y \
    BUILD_CONFIG=msm-kernel/${KERNEL_CONFIG} \
    KERNEL_KIT=${KERNEL_PREBUILT_PATH} \
    OUT_DIR=${WORKDIR}/out/${KERNEL_DEFCONFIG} \
    EXT_MODULES=${EXT_MODULES} \
    ROOTDIR=${WORKDIR}/ \
    MODULE_DRM_MSM=m \
    ${@bb.utils.contains('MACHINE_FEATURES', 'qti-vm', '', 'MODULE_DRM_LT9611UXD=m', d)} \
    MODULE_SYNX=y \
    INPLACE_COMPILE=y \
    MODULE_OUT=${WORKDIR}/display/vendor/qcom/opensource/display-drivers \
    KERNEL_UAPI_HEADERS_DIR=${STAGING_KERNEL_BUILDDIR} \
    LE_EXTRA_CFLAGS="-I${STAGING_DIR_HOST}/usr/include -I${STAGING_DIR_HOST}/usr/include/linux -I${WORKSPACE}/vendor/qcom/opensource/securemsm-kernel" \
    KBUILD_EXTRA_SYMBOLS="${KBUILD_EXTRA_SYMBOLS}" \
    ./build/build_module.sh
}

#####Add for DDK
do_compile:ddk_build() {
    cd ${KERNEL_PLATFORM_PATH}
    ENABLE_DDK_BUILD=${DDK_BUILD} \
    TARGET_BOARD_PLATFORM=${TARGET_BOARD_PLATFORM} \
    VARIANT=${KERNEL_DEFCONFIG_VARIANT} \
    BUILD_CONFIG=${KERNEL_BUILD_CONFIG} \
    EXT_MODULES=${EXT_MODULES} \
    KERNEL_KIT=${KERNEL_PREBUILT_PATH} \
    OUT_DIR=${INTERMEDIAT_KERNEL_PATH} \
    MODULE_OUT=${WORKDIR}/display/vendor/qcom/opensource/display-drivers/msm \
    ./build/build_module.sh
}

do_install() {
    install -d ${D}${sbindir}/initscripts
    install -m 755 ${WORKDIR}/start_display_le ${D}${sbindir}/initscripts
    install -d ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0755 ${B}/msm/msm_drm.ko -D ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    if ${@bb.utils.contains_any("BASEMACHINE", ["kera"], "true", "false", d)}; then
        install -m 0755 ${B}/bridge-drivers/lt9611uxd.ko -D ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    fi
    install -m 0644 ${WORKDIR}/display@.service -D ${D}${systemd_unitdir}/system/display@.service
    install -m 0755 ${WORKDIR}/display_load.conf -D ${D}${sysconfdir}/modules-load.d/display_load.conf
}

do_deploy() {
    install -d ${DEPLOYDIR}/kernel_modules
    cp -rp ${B}/msm/msm_drm.ko ${DEPLOYDIR}/kernel_modules
    if ${@bb.utils.contains_any("BASEMACHINE", ["kera"], "true", "false", d)}; then
        cp -rp ${B}/bridge-drivers/lt9611uxd.ko ${DEPLOYDIR}/kernel_modules
    fi

}

addtask do_deploy after do_install

FILES:${PN} += "${sysconfdir}/*"
FILES:${PN} += "/usr/sbin/initscripts/start_display_le"
FILES:${PN} += "${systemd_unitdir}/system/display@.service"
FILES:${PN} += "${nonarch_base_libdir}/modules/${KERNEL_VERSION}/*"
