/* Skeleton placeholders shown while data loads, shaped like the content that will replace them. */

export function SkeletonLine({ width = '100%', height = 12, style }) {
  return <span className="sk" style={{ width, height, ...style }} />;
}

/** A table card with avatar rows. */
export function SkeletonTable({ rows = 5, cols = 4 }) {
  return (
    <div className="card table-card sk-card" aria-busy="true" aria-label="Loading">
      <div className="sk-thead">{Array.from({ length: cols }).map((_, i) => <SkeletonLine key={i} width={i === 0 ? '18%' : '10%'} height={10} />)}</div>
      {Array.from({ length: rows }).map((_, r) => (
        <div key={r} className="sk-row">
          <span className="sk sk-circle" />
          <div className="sk-stack"><SkeletonLine width="38%" /><SkeletonLine width="24%" height={10} /></div>
          {Array.from({ length: cols - 1 }).map((_, c) => <SkeletonLine key={c} width="9%" />)}
        </div>
      ))}
    </div>
  );
}

/** A grid of job-style cards. */
export function SkeletonCards({ count = 6 }) {
  return (
    <div className="grid grid-cards" aria-busy="true" aria-label="Loading">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="card sk-card stack-sm">
          <div className="row gap-sm" style={{ gap: 12 }}>
            <span className="sk" style={{ width: 44, height: 44, borderRadius: 12 }} />
            <div className="sk-stack grow"><SkeletonLine width="70%" height={14} /><SkeletonLine width="40%" height={10} /></div>
          </div>
          <SkeletonLine width="60%" height={10} />
          <SkeletonLine /><SkeletonLine width="85%" />
          <div className="row gap-sm"><SkeletonLine width={60} height={22} /><SkeletonLine width={80} height={22} /><SkeletonLine width={54} height={22} /></div>
        </div>
      ))}
    </div>
  );
}

/** A detail page: header, KPI row and two content cards. */
export function SkeletonPage() {
  return (
    <div className="stack" aria-busy="true" aria-label="Loading">
      <div className="sk-stack"><SkeletonLine width={120} height={10} /><SkeletonLine width="34%" height={26} /><SkeletonLine width="48%" /></div>
      <div className="stats">{Array.from({ length: 4 }).map((_, i) => <div key={i} className="card sk-card sk-stack"><SkeletonLine width="50%" height={10} /><SkeletonLine width="30%" height={26} /></div>)}</div>
      <div className="layout-even">
        {[0, 1].map(i => (
          <div key={i} className="card sk-card stack-sm">
            <SkeletonLine width="40%" height={14} />
            {Array.from({ length: 5 }).map((_, j) => <SkeletonLine key={j} width={`${90 - j * 9}%`} />)}
          </div>
        ))}
      </div>
    </div>
  );
}
