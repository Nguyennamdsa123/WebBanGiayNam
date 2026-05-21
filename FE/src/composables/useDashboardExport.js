import { ref } from 'vue'
import axios from 'axios'
import * as ExcelJSModule from 'exceljs'
const ExcelJS = ExcelJSModule.default ?? ExcelJSModule

const saveAs = (blob, filename) => {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

const API = 'http://localhost:8080'

// ─── Formatters ──────────────────────────────────────────────────────────────
const fmt = (n) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(n ?? 0)
const fmtNum = (n) => new Intl.NumberFormat('vi-VN').format(n ?? 0)
const fmtDate = (str) => {
  if (!str) return ''
  const [y, m, d] = str.split('-')
  return `${d}/${m}/${y}`
}

// ─── ARGB color palette (8-char for ExcelJS) ─────────────────────────────────
const C = {
  navy:        'FF1E3A5F',
  darkBlue:    'FF2563EB',
  lightBlue:   'FFDBEAFE',
  midBlue:     'FF3B82F6',
  green:       'FF16A34A',
  lightGreen:  'FFDCFCE7',
  midGreen:    'FF22C55E',
  orange:      'FFEA580C',
  lightOrange: 'FFFED7AA',
  midOrange:   'FFF97316',
  purple:      'FF7C3AED',
  lightPurple: 'FFEDE9FE',
  midPurple:   'FF8B5CF6',
  red:         'FFDC2626',
  lightRed:    'FFFEE2E2',
  midRed:      'FFEF4444',
  gray:        'FF6B7280',
  lightGray:   'FFF9FAFB',
  midGray:     'FFE5E7EB',
  white:       'FFFFFFFF',
  yellow:      'FFD97706',
  lightYellow: 'FFFEF3C7',
  gold:        'FFFBBF24',
  silver:      'FFD1D5DB',
  bronze:      'FFFDBA74',
  text:        'FF111827',
  textMid:     'FF374151',
  textLight:   'FF6B7280',
}

// ─── ExcelJS style helpers ────────────────────────────────────────────────────
function border(color = 'FFE5E7EB') {
  const side = { style: 'thin', color: { argb: color } }
  return { top: side, bottom: side, left: side, right: side }
}

function fill(argb) {
  return { type: 'pattern', pattern: 'solid', fgColor: { argb } }
}

function applyHeaderStyle(cell, bgArgb, fontArgb = C.white, fontSize = 10) {
  cell.fill = fill(bgArgb)
  cell.font = { bold: true, color: { argb: fontArgb }, size: fontSize, name: 'Calibri' }
  cell.alignment = { horizontal: 'center', vertical: 'middle', wrapText: true }
  cell.border = border()
}

function applyDataCell(cell, bgArgb, opts = {}) {
  cell.fill = fill(bgArgb)
  cell.font = {
    bold: opts.bold ?? false,
    color: { argb: opts.fontColor ?? C.text },
    size: opts.fontSize ?? 10,
    name: 'Calibri',
  }
  cell.alignment = {
    horizontal: opts.align ?? 'left',
    vertical: 'middle',
    wrapText: opts.wrap ?? false,
  }
  cell.border = border()
}

function addBigTitle(ws, text, cols, bgArgb) {
  const r = ws.rowCount + 1
  ws.addRow([text])
  ws.mergeCells(r, 1, r, cols)
  const cell = ws.getCell(r, 1)
  cell.value = text
  cell.fill = fill(bgArgb)
  cell.font = { bold: true, color: { argb: C.white }, size: 14, name: 'Calibri' }
  cell.alignment = { horizontal: 'center', vertical: 'middle' }
  cell.border = border(bgArgb)
  ws.getRow(r).height = 38
}

function addSubTitle(ws, text, cols, bgArgb) {
  const r = ws.rowCount + 1
  ws.addRow([text])
  ws.mergeCells(r, 1, r, cols)
  const cell = ws.getCell(r, 1)
  cell.value = text
  cell.fill = fill(bgArgb)
  cell.font = { bold: true, color: { argb: C.white }, size: 11, name: 'Calibri' }
  cell.alignment = { horizontal: 'left', vertical: 'middle' }
  cell.border = border()
  ws.getRow(r).height = 28
}

function addTableHeader(ws, headers, bgArgb) {
  const r = ws.addRow(headers)
  r.height = 26
  r.eachCell((cell) => applyHeaderStyle(cell, bgArgb))
  return r
}

function addDataRow(ws, values, bgArgb, opts = {}) {
  const r = ws.addRow(values)
  r.height = opts.height ?? 22
  r.eachCell((cell, colNum) => {
    const cellOpts = opts.cellOpts?.[colNum] ?? opts
    applyDataCell(cell, bgArgb, cellOpts)
  })
  return r
}

function addEmptyRow(ws) {
  ws.addRow([])
}

// ─── Payment method labels ────────────────────────────────────────────────────
const PTTT_LABELS = {
  COD: 'COD - Thu tiền khi nhận hàng',
  VNPAY: 'VNPay - Thanh toán trực tuyến',
  TIEN_MAT: 'Tiền mặt',
  CHUYEN_KHOAN: 'Chuyển khoản ngân hàng',
  KET_HOP: 'Kết hợp',
}

// ─── Order status labels ──────────────────────────────────────────────────────
const STATUS_LABELS = {
  'Hoàn thành': 'Hoàn thành',
  COMPLETED: 'Hoàn thành',
  'Đang giao': 'Đang giao hàng',
  SHIPPING: 'Đang giao hàng',
  'Chờ xác nhận': 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  'Đã xác nhận': 'Đã xác nhận',
  'Đã hủy': 'Đã hủy',
  CANCELLED: 'Đã hủy',
  'Chờ lấy hàng': 'Chờ lấy hàng',
}

// ─── Main export function ─────────────────────────────────────────────────────
export function useDashboardExport() {
  const exporting = ref(false)

  async function exportToExcel({ startDate, endDate, sections }) {
    exporting.value = true

    try {
      const visible = sections.filter((s) => s.visible).map((s) => s.key)
      const params = { startDate, endDate }
      const d = {} // collected data

      // Fetch all data in parallel
      await Promise.allSettled([
        visible.includes('kpi') &&
          axios.get(`${API}/thong-ke`, { params }).then((r) => (d.kpi = r.data)),

        visible.includes('revenue') &&
          Promise.all([
            axios.get(`${API}/thong-ke/doanh-thu`, { params: { ...params, groupBy: 'DAY' } }),
            axios.get(`${API}/thong-ke/trang-thai-don-hang`, { params }),
          ]).then(([dt, os]) => {
            d.doanhThu = dt.data
            d.orderStatus = os.data
          }),

        visible.includes('brand') &&
          Promise.all([
            axios.get(`${API}/thong-ke/doanh-thu-thuong-hieu`, { params }),
            axios.get(`${API}/thong-ke/phuong-thuc-thanh-toan`, { params }),
          ]).then(([br, pm]) => {
            d.brand = br.data
            d.payment = pm.data
          }),

        visible.includes('topProducts') &&
          axios
            .get(`${API}/thong-ke/top-ban-chay`, { params: { ...params, top: 20 } })
            .then((r) => (d.topProducts = r.data)),

        visible.includes('defective') &&
          axios
            .get(`${API}/api/chi-tiet-tra-hang/san-pham-loi/thong-ke`)
            .then((r) => (d.defective = r.data?.data ?? r.data)),

        visible.includes('shipping') &&
          Promise.all([
            axios.get(`${API}/thong-ke/van-chuyen/thong-ke`, { params }),
            axios.get(`${API}/thong-ke/van-chuyen/free-ship`, { params }),
            axios.get(`${API}/thong-ke/van-chuyen/theo-ngay`, { params }),
            axios.get(`${API}/thong-ke/van-chuyen/khach-hang-tra`, { params }),
          ]).then(([st, fs, bd, cs]) => {
            d.shippingStats = st.data
            d.freeShip = fs.data
            d.shippingByDay = bd.data
            d.customerShipping = cs.data
          }),
      ])

      // ── Build workbook ─────────────────────────────────────────────────────
      const wb = new ExcelJS.Workbook()
      wb.creator = 'SD18 Sneaker Dashboard'
      wb.created = new Date()
      wb.views = [{ x: 0, y: 0, width: 10000, height: 20000, firstSheet: 0, activeTab: 0, visibility: 'visible' }]

      // ══════════════════════════════════════════════════════════════════════
      // COVER SHEET
      // ══════════════════════════════════════════════════════════════════════
      const cover = wb.addWorksheet('📊 Tổng Quan', {
        properties: { tabColor: { argb: C.navy } },
        pageSetup: { orientation: 'portrait', fitToPage: true, fitToWidth: 1 },
      })
      cover.columns = [{ width: 6 }, { width: 32 }, { width: 36 }, { width: 6 }]

      // Spacer
      cover.addRow([])
      cover.getRow(1).height = 10

      // Main title
      addBigTitle(cover, 'BÁO CÁO THỐNG KÊ KINH DOANH — SD18 SNEAKER', 4, C.navy)

      // Subtitle bar
      const subtitleRow = cover.addRow(['', 'Hệ thống quản lý cửa hàng giày SD18', '', ''])
      cover.mergeCells(subtitleRow.number, 2, subtitleRow.number, 3)
      subtitleRow.getCell(2).value = 'Hệ thống quản lý cửa hàng giày SD18'
      subtitleRow.getCell(2).fill = fill(C.midBlue)
      subtitleRow.getCell(2).font = { italic: true, color: { argb: C.white }, size: 11, name: 'Calibri' }
      subtitleRow.getCell(2).alignment = { horizontal: 'center', vertical: 'middle' }
      subtitleRow.height = 24
      ;[1, 4].forEach((c) => { subtitleRow.getCell(c).fill = fill(C.navy) })

      cover.addRow([])

      // Info cards
      const infos = [
        ['Kỳ báo cáo', `${fmtDate(startDate)} đến ${fmtDate(endDate)}`],
        ['Xuất lúc', new Date().toLocaleString('vi-VN', { dateStyle: 'full', timeStyle: 'short' })],
        [
          'Nội dung xuất',
          sections
            .filter((s) => s.visible)
            .map((s) => s.label)
            .join(' • '),
        ],
      ]

      infos.forEach(([label, value]) => {
        const r = cover.addRow(['', label, value, ''])
        cover.mergeCells(r.number, 1, r.number, 1)
        r.getCell(1).fill = fill(C.lightBlue)
        r.getCell(2).fill = fill(C.lightBlue)
        r.getCell(2).font = { bold: true, color: { argb: C.navy }, size: 11, name: 'Calibri' }
        r.getCell(2).alignment = { vertical: 'middle' }
        r.getCell(3).fill = fill(C.white)
        r.getCell(3).font = { color: { argb: C.textMid }, size: 11, name: 'Calibri' }
        r.getCell(3).alignment = { vertical: 'middle', wrapText: true }
        r.getCell(4).fill = fill(C.lightBlue)
        r.height = 28
      })

      // KPI summary on cover
      if (d.kpi) {
        cover.addRow([])
        cover.addRow([])
        addBigTitle(cover, 'CHỈ SỐ CHÍNH', 4, C.darkBlue)

        const kpiItems = [
          { label: 'Tổng Doanh Thu', value: fmt(d.kpi.totalRevenue), color: C.midGreen },
          { label: 'Tổng Đơn Hàng', value: fmtNum(d.kpi.totalOrders), color: C.midBlue },
          { label: 'Đơn Hoàn Thành', value: fmtNum(d.kpi.completedOrders), color: C.midGreen },
          { label: 'Đơn Bị Hủy', value: fmtNum(d.kpi.cancelledOrders), color: C.midRed },
          { label: 'Khách Hàng Mới', value: fmtNum(d.kpi.newCustomers), color: C.midPurple },
          { label: 'Giá Trị Trung Bình / Đơn', value: fmt(d.kpi.avgOrderValue), color: C.midOrange },
        ]

        kpiItems.forEach((item, i) => {
          const bg = i % 2 === 0 ? C.white : C.lightGray
          const r = cover.addRow(['', item.label, item.value, ''])
          r.getCell(1).fill = fill(bg)
          r.getCell(2).fill = fill(bg)
          r.getCell(2).font = { bold: true, color: { argb: C.textMid }, size: 11, name: 'Calibri' }
          r.getCell(2).alignment = { vertical: 'middle' }
          r.getCell(2).border = border()
          r.getCell(3).fill = fill(bg)
          r.getCell(3).font = { bold: true, color: { argb: item.color }, size: 13, name: 'Calibri' }
          r.getCell(3).alignment = { horizontal: 'right', vertical: 'middle' }
          r.getCell(3).border = border()
          r.getCell(4).fill = fill(bg)
          r.height = 28
        })
      }

      // ══════════════════════════════════════════════════════════════════════
      // SHEET 1: Doanh Thu & Đơn Hàng
      // ══════════════════════════════════════════════════════════════════════
      if (visible.includes('revenue')) {
        const ws = wb.addWorksheet('💰 Doanh Thu', {
          properties: { tabColor: { argb: C.green } },
        })
        ws.columns = [
          { width: 20 },
          { width: 24 },
          { width: 16 },
          { width: 4 },
        ]

        addBigTitle(ws, 'DOANH THU & TRẠNG THÁI ĐƠN HÀNG', 4, C.navy)
        addEmptyRow(ws)

        // Revenue by time
        if (d.doanhThu?.length > 0) {
          addSubTitle(ws, 'DOANH THU THEO THỜI GIAN', 4, C.green)
          addTableHeader(ws, ['Thời gian', 'Doanh thu (VNĐ)', 'Số đơn hàng', ''], C.navy)

          d.doanhThu.forEach((row, i) => {
            const bg = i % 2 === 0 ? C.white : C.lightGreen
            const r = ws.addRow([row.label, null, row.soDonHang, ''])
            r.getCell(2).value = row.doanhThu
            r.getCell(2).numFmt = '#,##0 "₫"'
            r.height = 22
            r.eachCell((cell) => applyDataCell(cell, bg))
            r.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
            r.getCell(3).alignment = { horizontal: 'center', vertical: 'middle' }
          })

          // Total row
          const totalRevenue = d.doanhThu.reduce((s, r) => s + (r.doanhThu ?? 0), 0)
          const totalOrders = d.doanhThu.reduce((s, r) => s + (r.soDonHang ?? 0), 0)
          const totRow = ws.addRow(['TỔNG CỘNG', null, totalOrders, ''])
          totRow.getCell(2).value = totalRevenue
          totRow.getCell(2).numFmt = '#,##0 "₫"'
          totRow.height = 26
          totRow.eachCell((cell) => {
            cell.fill = fill(C.lightBlue)
            cell.font = { bold: true, color: { argb: C.navy }, size: 11, name: 'Calibri' }
            cell.alignment = { vertical: 'middle' }
            cell.border = border(C.darkBlue)
          })
          totRow.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
          totRow.getCell(3).alignment = { horizontal: 'center', vertical: 'middle' }
        }

        addEmptyRow(ws)

        // Order status
        if (d.orderStatus?.length > 0) {
          addSubTitle(ws, 'THỐNG KÊ TRẠNG THÁI ĐƠN HÀNG', 4, C.darkBlue)
          addTableHeader(ws, ['Trạng thái', 'Số đơn', '', ''], C.navy)

          const statusColors = {
            'Hoàn thành': C.lightGreen,
            'Đang giao hàng': C.lightBlue,
            'Đã hủy': C.lightRed,
          }

          d.orderStatus.forEach((row, i) => {
            const label = STATUS_LABELS[row.status] ?? row.status
            const bg = statusColors[label] ?? (i % 2 === 0 ? C.white : C.lightGray)
            const r = ws.addRow([label, row.count, '', ''])
            r.height = 22
            r.eachCell((cell) => applyDataCell(cell, bg))
            r.getCell(2).alignment = { horizontal: 'center', vertical: 'middle' }
          })
        }
      }

      // ══════════════════════════════════════════════════════════════════════
      // SHEET 2: Thương Hiệu & PTTT
      // ══════════════════════════════════════════════════════════════════════
      if (visible.includes('brand')) {
        const ws = wb.addWorksheet('🏷️ Thương Hiệu & TT', {
          properties: { tabColor: { argb: C.purple } },
        })
        ws.columns = [
          { width: 28 },
          { width: 24 },
          { width: 16 },
          { width: 4 },
        ]

        addBigTitle(ws, 'THƯƠNG HIỆU & PHƯƠNG THỨC THANH TOÁN', 4, C.navy)
        addEmptyRow(ws)

        // Brand revenue
        if (d.brand?.length > 0) {
          addSubTitle(ws, 'DOANH THU THEO THƯƠNG HIỆU', 4, C.purple)
          addTableHeader(ws, ['Thương hiệu', 'Doanh thu (VNĐ)', 'Số lượng bán', ''], C.navy)

          d.brand.forEach((row, i) => {
            const bg = i % 2 === 0 ? C.white : C.lightPurple
            const r = ws.addRow([row.thuongHieu ?? 'Không rõ', null, row.soLuong, ''])
            r.getCell(2).value = row.doanhThu
            r.getCell(2).numFmt = '#,##0 "₫"'
            r.height = 22
            r.eachCell((cell) => applyDataCell(cell, bg))
            r.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
            r.getCell(3).alignment = { horizontal: 'center', vertical: 'middle' }
          })
        }

        addEmptyRow(ws)

        // Payment method
        if (d.payment?.length > 0) {
          addSubTitle(ws, 'DOANH THU THEO PHƯƠNG THỨC THANH TOÁN', 4, C.darkBlue)
          addTableHeader(ws, ['Phương thức thanh toán', 'Doanh thu (VNĐ)', 'Số đơn', ''], C.navy)

          d.payment.forEach((row, i) => {
            const bg = i % 2 === 0 ? C.white : C.lightBlue
            const r = ws.addRow([PTTT_LABELS[row.phuongThuc] ?? row.phuongThuc, null, row.soLuong, ''])
            r.getCell(2).value = row.doanhThu
            r.getCell(2).numFmt = '#,##0 "₫"'
            r.height = 22
            r.eachCell((cell) => applyDataCell(cell, bg))
            r.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
            r.getCell(3).alignment = { horizontal: 'center', vertical: 'middle' }
          })
        }
      }

      // ══════════════════════════════════════════════════════════════════════
      // SHEET 3: Top Sản Phẩm
      // ══════════════════════════════════════════════════════════════════════
      if (visible.includes('topProducts') && d.topProducts?.length > 0) {
        const ws = wb.addWorksheet('🏆 Top Sản Phẩm', {
          properties: { tabColor: { argb: C.yellow } },
        })
        ws.columns = [
          { width: 6 },
          { width: 16 },
          { width: 40 },
          { width: 18 },
          { width: 24 },
        ]

        addBigTitle(ws, 'TOP SẢN PHẨM BÁN CHẠY', 5, C.navy)
        addEmptyRow(ws)
        addTableHeader(ws, ['#', 'Mã sản phẩm', 'Tên sản phẩm', 'Số lượng bán', 'Doanh thu (VNĐ)'], C.navy)

        const medalBg = [C.gold, C.silver, C.bronze]
        const medalFont = ['FF92400E', 'FF374151', 'FF9A3412']

        d.topProducts.forEach((sp, i) => {
          const isMedal = i < 3
          const bg = isMedal ? medalBg[i] : i % 2 === 0 ? C.white : C.lightYellow
          const r = ws.addRow([i + 1, sp.maSanPham, sp.tenSanPham, sp.tongSoLuongBan, null])
          r.getCell(5).value = sp.tongDoanhThu
          r.getCell(5).numFmt = '#,##0 "₫"'
          r.height = 24
          r.eachCell((cell) => {
            applyDataCell(cell, bg, {
              bold: isMedal,
              fontColor: isMedal ? medalFont[i] : C.text,
            })
          })
          r.getCell(1).alignment = { horizontal: 'center', vertical: 'middle' }
          r.getCell(4).alignment = { horizontal: 'center', vertical: 'middle' }
          r.getCell(5).alignment = { horizontal: 'right', vertical: 'middle' }
        })

        // Totals
        const totQty = d.topProducts.reduce((s, r) => s + (r.tongSoLuongBan ?? 0), 0)
        const totRev = d.topProducts.reduce((s, r) => s + (r.tongDoanhThu ?? 0), 0)
        const totRow = ws.addRow(['', '', 'TỔNG CỘNG (TOP 20)', totQty, null])
        totRow.getCell(5).value = totRev
        totRow.getCell(5).numFmt = '#,##0 "₫"'
        totRow.height = 28
        totRow.eachCell((cell) => {
          cell.fill = fill(C.lightBlue)
          cell.font = { bold: true, color: { argb: C.navy }, size: 11, name: 'Calibri' }
          cell.alignment = { vertical: 'middle' }
          cell.border = border(C.darkBlue)
        })
        totRow.getCell(4).alignment = { horizontal: 'center', vertical: 'middle' }
        totRow.getCell(5).alignment = { horizontal: 'right', vertical: 'middle' }
      }

      // ══════════════════════════════════════════════════════════════════════
      // SHEET 4: Sản Phẩm Tồn Kho / Lỗi
      // ══════════════════════════════════════════════════════════════════════
      if (visible.includes('defective') && d.defective) {
        const ws = wb.addWorksheet('⚠️ Sản Phẩm Tồn & Lỗi', {
          properties: { tabColor: { argb: C.red } },
        })
        ws.columns = [{ width: 40 }, { width: 20 }, { width: 24 }, { width: 4 }]

        addBigTitle(ws, 'THỐNG KÊ SẢN PHẨM TRẢ HÀNG / LỖI', 4, C.navy)
        addEmptyRow(ws)

        // KPI summary
        addSubTitle(ws, 'CHỈ SỐ TỔNG QUAN', 4, C.red)
        const kpiHdr = addTableHeader(ws, ['Chỉ số', 'Giá trị', '', ''], C.navy)

        const defKpis = [
          ['Tổng loại sản phẩm bị trả', fmtNum(d.defective.tongSanPhamLoi)],
          ['Tổng số lượng sản phẩm bị trả', fmtNum(d.defective.tongSoLuong)],
          ['Tổng giá trị hàng trả', fmt(d.defective.tongGiaTri)],
        ]

        defKpis.forEach(([k, v], i) => {
          const bg = i % 2 === 0 ? C.white : C.lightRed
          const r = ws.addRow([k, v, '', ''])
          r.height = 24
          r.eachCell((cell) => applyDataCell(cell, bg))
          r.getCell(2).font = { bold: true, color: { argb: C.red }, size: 12, name: 'Calibri' }
          r.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
        })

        // Product breakdown
        const theoSP = d.defective.theoSanPham
        if (theoSP && Object.keys(theoSP).length > 0) {
          addEmptyRow(ws)
          addSubTitle(ws, 'CHI TIẾT THEO SẢN PHẨM', 4, C.red)
          addTableHeader(ws, ['Tên sản phẩm', 'Số lượng trả', '', ''], C.navy)

          const sorted = Object.entries(theoSP).sort((a, b) => b[1] - a[1])
          sorted.forEach(([name, qty], i) => {
            const bg = i % 2 === 0 ? C.white : C.lightRed
            const r = ws.addRow([name, qty, '', ''])
            r.height = 22
            r.eachCell((cell) => applyDataCell(cell, bg))
            r.getCell(2).alignment = { horizontal: 'center', vertical: 'middle' }
          })
        }
      }

      // ══════════════════════════════════════════════════════════════════════
      // SHEET 5: Vận Chuyển
      // ══════════════════════════════════════════════════════════════════════
      if (visible.includes('shipping')) {
        const ws = wb.addWorksheet('📦 Vận Chuyển', {
          properties: { tabColor: { argb: C.orange } },
        })
        ws.columns = [{ width: 38 }, { width: 24 }, { width: 18 }, { width: 4 }]

        addBigTitle(ws, 'THỐNG KÊ CHI PHÍ VẬN CHUYỂN', 4, C.navy)
        addEmptyRow(ws)

        // KPI cards
        addSubTitle(ws, 'CHỈ SỐ VẬN CHUYỂN', 4, C.orange)
        addTableHeader(ws, ['Chỉ số', 'Giá trị', '', ''], C.navy)

        const shippingKpis = []
        if (d.shippingStats) {
          shippingKpis.push(['Tổng chi phí vận chuyển (trả GHN)', fmt(d.shippingStats.totalCostForShippingUnit)])
          shippingKpis.push(['Tổng đơn có vận chuyển', fmtNum(d.shippingStats.totalOrders)])
          shippingKpis.push(['Chi phí vận chuyển TB / đơn', fmt(d.shippingStats.avgCostPerOrder)])
        }
        if (d.freeShip) {
          shippingKpis.push(['Số đơn Free Ship', fmtNum(d.freeShip.freeShipCount)])
          shippingKpis.push(['Số đơn khách trả phí ship', fmtNum(d.freeShip.paidShipCount)])
          shippingKpis.push(['Tỷ lệ Free Ship', String(d.freeShip.freeShipPercentage)])
          shippingKpis.push(['Tổng thất thu do Free Ship', fmt(d.freeShip.totalLossDueToFreeShip)])
        }
        if (d.customerShipping) {
          shippingKpis.push(['Tổng tiền ship khách hàng trả', fmt(d.customerShipping.totalCustomerPaid)])
          shippingKpis.push(['TB tiền ship khách hàng trả/đơn', fmt(d.customerShipping.avgCustomerPaid)])
          shippingKpis.push(['Số đơn khách trả ship', fmtNum(d.customerShipping.orderCount)])
        }

        shippingKpis.forEach(([k, v], i) => {
          const bg = i % 2 === 0 ? C.white : C.lightOrange
          const r = ws.addRow([k, v, '', ''])
          r.height = 24
          r.eachCell((cell) => applyDataCell(cell, bg))
          r.getCell(2).font = { bold: true, color: { argb: C.orange }, size: 11, name: 'Calibri' }
          r.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
        })

        // By day table
        if (d.shippingByDay?.length > 0) {
          addEmptyRow(ws)
          addSubTitle(ws, 'CHI PHÍ VẬN CHUYỂN THEO NGÀY', 4, C.orange)
          addTableHeader(ws, ['Ngày', 'Tổng chi phí (VNĐ)', 'Số đơn', ''], C.navy)

          d.shippingByDay.forEach((row, i) => {
            const bg = i % 2 === 0 ? C.white : C.lightOrange
            const r = ws.addRow([row.date, null, row.orderCount, ''])
            r.getCell(2).value = row.totalCost
            r.getCell(2).numFmt = '#,##0 "₫"'
            r.height = 22
            r.eachCell((cell) => applyDataCell(cell, bg))
            r.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
            r.getCell(3).alignment = { horizontal: 'center', vertical: 'middle' }
          })

          // Total
          const totCost = d.shippingByDay.reduce((s, r) => s + (r.totalCost ?? 0), 0)
          const totOrd = d.shippingByDay.reduce((s, r) => s + (r.orderCount ?? 0), 0)
          const totR = ws.addRow(['TỔNG CỘNG', null, totOrd, ''])
          totR.getCell(2).value = totCost
          totR.getCell(2).numFmt = '#,##0 "₫"'
          totR.height = 26
          totR.eachCell((cell) => {
            cell.fill = fill(C.lightBlue)
            cell.font = { bold: true, color: { argb: C.navy }, size: 11, name: 'Calibri' }
            cell.border = border(C.darkBlue)
          })
          totR.getCell(2).alignment = { horizontal: 'right', vertical: 'middle' }
          totR.getCell(3).alignment = { horizontal: 'center', vertical: 'middle' }
        }
      }

      // ── Set first sheet as active ──────────────────────────────────────────
      wb.views = [{ activeTab: 0 }]

      // ── Generate & download ───────────────────────────────────────────────
      const dateStr = `${fmtDate(startDate)}_${fmtDate(endDate)}`.replace(/\//g, '-')
      const buf = await wb.xlsx.writeBuffer()
      saveAs(
        new Blob([buf], {
          type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        }),
        `BaoCaoThongKe_${dateStr}.xlsx`
      )
    } catch (e) {
      console.error('Export Excel failed:', e)
      throw e
    } finally {
      exporting.value = false
    }
  }

  return { exporting, exportToExcel }
}
