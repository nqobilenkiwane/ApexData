import { useState, useEffect } from 'react'
import {
  BarChart,
  Bar,
  ComposedChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  ReferenceLine
} from 'recharts'

const BASE_URL = 'https://apexdata-production-dc24.up.railway.app'

const SYMBOLS = [
  { code: 'DXY', label: 'DXY (US Dollar)' },
  { code: 'EUR', label: 'EUR (Euro FX)' },
  { code: 'GBP', label: 'GBP (British Pound)' },
  { code: 'NAS100', label: 'NAS100 (Nasdaq 100)' },
  { code: 'US30', label: 'US30 (Dow Jones)' },
  { code: 'SPX', label: 'SPX (S&P 500)' },
  { code: 'RUT', label: 'RUT (Russell 2000)' },
  { code: 'XAUUSD', label: 'XAUUSD (Gold)' },
  { code: 'XAGUSD', label: 'XAGUSD (Silver)' }
]

const formatNum = (val) => {
  if (val === null || val === undefined) return '-'
  return Number(val).toLocaleString('en-US')
}

const formatSignedNum = (val) => {
  if (val === null || val === undefined) return '-'
  const num = Number(val)
  const formatted = Math.abs(num).toLocaleString('en-US')
  if (num > 0) return `+${formatted}`
  if (num < 0) return `-${formatted}`
  return '0'
}

const formatSignedPct = (val) => {
  if (val === null || val === undefined) return '-'
  const num = Number(val)
  return `${num > 0 ? '+' : ''}${num.toFixed(2)}%`
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  const d = new Date(`${dateStr}T00:00:00`)
  if (isNaN(d.getTime())) return dateStr
  return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })
}

const formatShortAxisDate = (dateStr) => {
  if (!dateStr) return ''
  const d = new Date(`${dateStr}T00:00:00`)
  if (isNaN(d.getTime())) return dateStr
  return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' })
}

const getDeltaColor = (val) => {
  if (val > 0) return '#00ff88'
  if (val < 0) return '#ff3366'
  return '#888888'
}

export function CotSummaryView({ onSelectSymbol }) {
  const [rows, setRows] = useState([])
  const [loading, setLoading] = useState(true)
  const [hoveredRow, setHoveredRow] = useState(null)

  useEffect(() => {
    fetch(`${BASE_URL}/api/cot/summary`)
      .then((res) => (res.ok ? res.json() : []))
      .then((data) => {
        setRows(Array.isArray(data) ? data : [])
        setLoading(false)
      })
      .catch((err) => {
        console.error('Error fetching COT summary:', err)
        setLoading(false)
      })
  }, [])

  if (loading) {
    return <div style={styles.container}><div style={styles.empty}>Loading COT Summary...</div></div>
  }

  const latestDate = rows.length > 0 ? formatDate(rows[0].reportDate) : null

  return (
    <div style={styles.container}>
      <div style={styles.header}>
        <div>
          <h2 style={styles.title}>COT SUMMARY (NON-COMMERCIAL)</h2>
          <span style={styles.subtitle}>
            Click any asset to inspect weekly institutional history
          </span>
        </div>
        {latestDate && <span style={styles.dateBadge}>Report Date: {latestDate}</span>}
      </div>

      {/* STACKED LONG % vs SHORT % CHART */}
      {rows.length > 0 && (
        <div style={styles.chartCard}>
          <div style={styles.legendRow}>
            <span style={styles.legendItem}><span style={{ ...styles.dot, backgroundColor: '#2563EB' }} /> Long %</span>
            <span style={styles.legendItem}><span style={{ ...styles.dot, backgroundColor: '#ff3366' }} /> Short %</span>
          </div>
          <div style={{ height: '240px', width: '100%' }}>
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={rows} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#222222" vertical={false} />
                <XAxis dataKey="symbol" stroke="#888888" tick={{ fill: '#CCCCCC', fontSize: 12 }} />
                <YAxis stroke="#888888" tick={{ fill: '#888888', fontSize: 12 }} domain={[0, 100]} unit="%" />
                <Tooltip
                  cursor={{ fill: '#1a1a1a' }}
                  contentStyle={styles.tooltipBox}
                  formatter={(value, name) => [`${Number(value).toFixed(2)}%`, name === 'longPct' ? 'Long %' : 'Short %']}
                />
                <ReferenceLine y={50} stroke="#555555" strokeDasharray="4 4" />
                <Bar dataKey="longPct" stackId="a" fill="#2563EB" radius={[0, 0, 0, 0]} />
                <Bar dataKey="shortPct" stackId="a" fill="#ff3366" radius={[3, 3, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

      {/* SUMMARY TABLE */}
      <div style={styles.tableWrapper}>
        <table style={styles.table}>
          <thead>
            <tr style={styles.headerRow}>
              <th style={styles.th}>Symbol</th>
              <th style={styles.thRight}>Long Contracts</th>
              <th style={styles.thRight}>Short Contracts</th>
              <th style={styles.thRight}>Δ Long</th>
              <th style={styles.thRight}>Δ Short</th>
              <th style={styles.thRight}>Long %</th>
              <th style={styles.thRight}>Short %</th>
              <th style={styles.thRight}>Net % Chg</th>
              <th style={styles.thRight}>Net Position</th>
              <th style={styles.thRight}>Open Interest</th>
              <th style={styles.thRight}>Δ OI</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr
                key={row.symbol}
                onClick={() => onSelectSymbol(row.symbol)}
                onMouseEnter={() => setHoveredRow(row.symbol)}
                onMouseLeave={() => setHoveredRow(null)}
                style={{
                  ...styles.row,
                  cursor: 'pointer',
                  backgroundColor: hoveredRow === row.symbol ? '#18181D' : 'transparent'
                }}
              >
                <td style={styles.tdBold}>{row.symbol}</td>
                <td style={styles.tdRight}>{formatNum(row.longContracts)}</td>
                <td style={styles.tdRight}>{formatNum(row.shortContracts)}</td>
                <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.deltaLong) }}>
                  {formatSignedNum(row.deltaLong)}
                </td>
                <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.deltaShort) }}>
                  {formatSignedNum(row.deltaShort)}
                </td>
                <td style={{ ...styles.tdRightBold, color: '#60A5FA' }}>{Number(row.longPct).toFixed(2)}%</td>
                <td style={{ ...styles.tdRight, color: '#FCA5A5' }}>{Number(row.shortPct).toFixed(2)}%</td>
                <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.netChangePct) }}>
                  {formatSignedPct(row.netChangePct)}
                </td>
                <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.netPosition) }}>
                  {formatSignedNum(row.netPosition)}
                </td>
                <td style={styles.tdRightMuted}>{formatNum(row.openInterest)}</td>
                <td style={{ ...styles.tdRight, color: getDeltaColor(row.deltaOpenInterest) }}>
                  {formatSignedNum(row.deltaOpenInterest)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

export function CotHistoryView({ symbol, onSymbolChange }) {
  const [rows, setRows] = useState([])
  const [limit, setLimit] = useState(26)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    setLoading(true)
    fetch(`${BASE_URL}/api/cot/history?symbol=${encodeURIComponent(symbol)}&limit=${limit}`)
      .then((res) => (res.ok ? res.json() : []))
      .then((data) => {
        setRows(Array.isArray(data) ? data : [])
        setLoading(false)
      })
      .catch((err) => {
        console.error('Error fetching COT history:', err)
        setLoading(false)
      })
  }, [symbol, limit])

  // Chronological order (oldest -> newest) for the chart
  const chartData = [...rows].reverse().map((r) => ({
    ...r,
    axisDate: formatShortAxisDate(r.reportDate)
  }))

  return (
    <div style={styles.container}>
      <div style={styles.header}>
        <div>
          <h2 style={styles.title}>COT DATA HISTORY</h2>
          <span style={styles.subtitle}>Weekly Non-Commercial Contract Shifts</span>
        </div>

        <div style={styles.controls}>
          <select
            value={symbol}
            onChange={(e) => onSymbolChange(e.target.value)}
            style={styles.select}
          >
            {SYMBOLS.map((s) => (
              <option key={s.code} value={s.code} style={{ backgroundColor: '#111111' }}>
                {s.label}
              </option>
            ))}
          </select>

          <div style={styles.rangeGroup}>
            {[13, 26, 52].map((w) => (
              <button
                key={w}
                onClick={() => setLimit(w)}
                style={{
                  ...styles.rangeBtn,
                  ...(limit === w ? styles.rangeBtnActive : {})
                }}
              >
                {w}W
              </button>
            ))}
          </div>
        </div>
      </div>

      {loading ? (
        <div style={styles.empty}>Loading {symbol} COT History...</div>
      ) : (
        <>
          {/* LONG vs SHORT BARS + LONG % OVERLAY */}
          {chartData.length > 0 && (
            <div style={styles.chartCard}>
              <div style={styles.legendRow}>
                <span style={styles.legendItem}><span style={{ ...styles.dot, backgroundColor: '#2563EB' }} /> Long Contracts</span>
                <span style={styles.legendItem}><span style={{ ...styles.dot, backgroundColor: '#ff3366' }} /> Short Contracts</span>
                <span style={styles.legendItem}><span style={{ ...styles.dot, backgroundColor: '#EAB308' }} /> Long %</span>
              </div>
              <div style={{ height: '300px', width: '100%' }}>
                <ResponsiveContainer width="100%" height="100%">
                  <ComposedChart data={chartData} margin={{ top: 10, right: 10, left: 0, bottom: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#222222" vertical={false} />
                    <XAxis dataKey="axisDate" stroke="#888888" tick={{ fill: '#888888', fontSize: 11 }} minTickGap={25} />
                    <YAxis yAxisId="left" stroke="#888888" tick={{ fill: '#888888', fontSize: 11 }} />
                    <YAxis yAxisId="right" orientation="right" stroke="#EAB308" domain={[0, 100]} unit="%" tick={{ fill: '#EAB308', fontSize: 11 }} />
                    <Tooltip
                      cursor={{ fill: '#1a1a1a' }}
                      contentStyle={styles.tooltipBox}
                      formatter={(value, name) => {
                        if (name === 'longPct') return [`${Number(value).toFixed(2)}%`, 'Long %']
                        if (name === 'longContracts') return [formatNum(value), 'Long Contracts']
                        if (name === 'shortContracts') return [formatNum(value), 'Short Contracts']
                        return [value, name]
                      }}
                    />
                    <Bar yAxisId="left" dataKey="longContracts" stackId="pos" fill="#2563EB" />
                    <Bar yAxisId="left" dataKey="shortContracts" stackId="pos" fill="#ff3366" />
                    <Line yAxisId="right" type="monotone" dataKey="longPct" stroke="#EAB308" strokeWidth={2} dot={false} />
                  </ComposedChart>
                </ResponsiveContainer>
              </div>
            </div>
          )}

          {/* WEEKLY HISTORY TABLE */}
          <div style={styles.tableWrapper}>
            <table style={styles.table}>
              <thead>
                <tr style={styles.headerRow}>
                  <th style={styles.th}>Date</th>
                  <th style={styles.thRight}>Net % Chg</th>
                  <th style={styles.thRight}>Long Contracts</th>
                  <th style={styles.thRight}>Short Contracts</th>
                  <th style={styles.thRight}>Δ Long</th>
                  <th style={styles.thRight}>Δ Short</th>
                  <th style={styles.thRight}>Long %</th>
                  <th style={styles.thRight}>Short %</th>
                  <th style={styles.thRight}>Net Position</th>
                  <th style={styles.thRight}>Open Interest</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((row) => (
                  <tr key={row.reportDate} style={styles.row}>
                    <td style={styles.tdBold}>{formatDate(row.reportDate)}</td>
                    <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.netChangePct) }}>
                      {formatSignedPct(row.netChangePct)}
                    </td>
                    <td style={styles.tdRight}>{formatNum(row.longContracts)}</td>
                    <td style={styles.tdRight}>{formatNum(row.shortContracts)}</td>
                    <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.deltaLong) }}>
                      {formatSignedNum(row.deltaLong)}
                    </td>
                    <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.deltaShort) }}>
                      {formatSignedNum(row.deltaShort)}
                    </td>
                    <td style={{ ...styles.tdRightBold, color: '#60A5FA' }}>{Number(row.longPct).toFixed(2)}%</td>
                    <td style={{ ...styles.tdRight, color: '#FCA5A5' }}>{Number(row.shortPct).toFixed(2)}%</td>
                    <td style={{ ...styles.tdRightBold, color: getDeltaColor(row.netPosition) }}>
                      {formatSignedNum(row.netPosition)}
                    </td>
                    <td style={styles.tdRightMuted}>{formatNum(row.openInterest)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  )
}

const styles = {
  container: { maxWidth: '1400px', margin: '0 auto', backgroundColor: '#111111', borderRadius: '8px', padding: '25px', border: '1px solid #222222' },
  header: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '16px', borderBottom: '2px solid #2563EB', paddingBottom: '15px', marginBottom: '20px' },
  title: { margin: 0, fontSize: '1.2rem', color: '#FFFFFF', letterSpacing: '1px' },
  subtitle: { color: '#888888', fontSize: '0.84rem', marginTop: '4px', display: 'block' },
  dateBadge: { backgroundColor: '#18181D', border: '1px solid #2A2A32', color: '#CCCCCC', padding: '6px 12px', borderRadius: '6px', fontSize: '0.82rem' },
  controls: { display: 'flex', alignItems: 'center', gap: '12px', flexWrap: 'wrap' },
  select: { backgroundColor: '#18181D', color: '#FFFFFF', border: '1px solid #2A2A32', borderRadius: '6px', padding: '8px 12px', fontSize: '0.9rem', fontWeight: '600', cursor: 'pointer', outline: 'none' },
  rangeGroup: { display: 'flex', gap: '6px' },
  rangeBtn: { backgroundColor: '#18181D', color: '#888888', border: '1px solid #2A2A32', borderRadius: '6px', padding: '7px 12px', fontSize: '0.82rem', fontWeight: '600', cursor: 'pointer' },
  rangeBtnActive: { backgroundColor: 'rgba(37, 99, 235, 0.2)', color: '#FFFFFF', borderColor: '#2563EB' },
  chartCard: { backgroundColor: '#0A0A0C', border: '1px solid #1E1E24', borderRadius: '8px', padding: '18px', marginBottom: '24px' },
  legendRow: { display: 'flex', gap: '18px', marginBottom: '12px', fontSize: '0.82rem', color: '#CCCCCC' },
  legendItem: { display: 'flex', alignItems: 'center', gap: '6px' },
  dot: { width: '10px', height: '10px', borderRadius: '2px', display: 'inline-block' },
  tooltipBox: { backgroundColor: '#000000', border: '1px solid #222222', borderRadius: '6px', color: '#FFFFFF', fontSize: '0.84rem' },
  tableWrapper: { overflowX: 'auto' },
  table: { width: '100%', borderCollapse: 'collapse', fontSize: '0.88rem' },
  headerRow: { borderBottom: '1px solid #222222', color: '#888888', textTransform: 'uppercase', fontSize: '0.75rem', letterSpacing: '0.7px' },
  th: { textAlign: 'left', padding: '12px 10px' },
  thRight: { textAlign: 'right', padding: '12px 10px' },
  row: { borderBottom: '1px solid #1A1A1A' },
  tdBold: { padding: '12px 10px', color: '#FFFFFF', fontWeight: '600', whiteSpace: 'nowrap' },
  tdRight: { padding: '12px 10px', textAlign: 'right', color: '#E4E4E7', whiteSpace: 'nowrap' },
  tdRightBold: { padding: '12px 10px', textAlign: 'right', fontWeight: '600', whiteSpace: 'nowrap' },
  tdRightMuted: { padding: '12px 10px', textAlign: 'right', color: '#888888', whiteSpace: 'nowrap' },
  empty: { color: '#888888', textAlign: 'center', padding: '50px 20px', fontSize: '0.95rem' }
}