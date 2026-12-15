import { useId } from 'react'
import { useTheme } from '../context/ThemeContext'

/*
  "Factory Pulse": an original SVG of an automobile assembly line.
  Two robotic arms work over a moving conveyor that carries cars, sensors stream data
  to an AI core, and a scanning beam sweeps the line. All motion is CSS and stops in reduced-motion mode.
*/

function Car({ variant = 'sedan', tone = 'var(--c1)', gradId }) {
  // Side-profile car bodies; origin is the bottom-left at the belt surface (y = 0).
  const bodies = {
    sedan: 'M4 -14 Q4 -22 14 -23 L30 -25 L44 -38 Q48 -41 56 -41 L80 -41 Q88 -41 93 -36 L104 -25 L118 -22 Q126 -20 126 -12 L126 -8 L4 -8 Z',
    suv: 'M4 -14 Q4 -26 14 -27 L26 -28 L36 -44 Q39 -48 46 -48 L98 -48 Q105 -48 108 -42 L116 -28 L122 -26 Q128 -24 128 -14 L128 -8 L4 -8 Z',
    pickup: 'M4 -14 Q4 -24 12 -25 L28 -26 L36 -42 Q39 -45 45 -45 L70 -45 Q74 -45 74 -40 L74 -27 L124 -27 Q128 -27 128 -22 L128 -8 L4 -8 Z',
  }
  const windows = {
    sedan: 'M38 -26 L48 -36 Q50 -38 54 -38 L64 -38 L64 -26 Z M68 -26 L68 -38 L80 -38 Q85 -38 88 -34 L96 -26 Z',
    suv: 'M32 -30 L40 -43 Q42 -45 46 -45 L68 -45 L68 -30 Z M72 -30 L72 -45 L96 -45 Q101 -45 103 -41 L110 -30 Z',
    pickup: 'M32 -28 L39 -40 Q41 -42 45 -42 L70 -42 L70 -28 Z',
  }
  return (
    <g>
      <ellipse cx="66" cy="0" rx="62" ry="3" fill="#0f172a" opacity=".12" />
      <path d={bodies[variant]} fill={`url(#${gradId})`} style={{ stroke: tone }} strokeWidth="1.2" />
      <path d={windows[variant]} fill="#e0f2fe" opacity=".85" />
      <rect x="112" y="-20" width="8" height="3" rx="1.5" fill="#fde68a" />
      <rect x="6" y="-19" width="6" height="3" rx="1.5" fill="#fca5a5" />
      {[30, 102].map((cx) => (
        <g key={cx}>
          <circle cx={cx} cy="-8" r="9" fill="#1e293b" />
          <circle cx={cx} cy="-8" r="4" fill="#cbd5e1" />
        </g>
      ))}
    </g>
  )
}

function RobotArm({ x, mirror = false, delay = '0s' }) {
  // Base pivot at (0,0); lower arm reaches up to the elbow, upper arm reaches down to the tool.
  const s = mirror ? -1 : 1
  const elbow = [40 * s, -112]
  const tool = [96 * s, -52]
  return (
    <g transform={`translate(${x} 300)`}>
      {/* pedestal */}
      <rect x="-26" y="-4" width="52" height="34" rx="8" fill="var(--steel)" />
      <rect x="-18" y="-16" width="36" height="16" rx="6" fill="var(--steel-dark)" />
      <g className="anim-arm" style={{ transformOrigin: '0px -10px', animation: `arm-lower 4.2s ease-in-out ${delay} infinite` }}>
        <path
          d={`M-9 -10 L${elbow[0] - 8} ${elbow[1]} L${elbow[0] + 8} ${elbow[1]} L9 -10 Z`}
          fill="var(--surface-strong)"
          stroke="var(--steel-dark)"
          strokeWidth="1.5"
          strokeLinejoin="round"
        />
        <circle cx="0" cy="-10" r="12" fill="var(--steel-dark)" />
        <circle cx="0" cy="-10" r="5" style={{ fill: 'var(--c2)' }} />
        <g style={{ transformOrigin: `${elbow[0]}px ${elbow[1]}px`, animation: `arm-upper 4.2s ease-in-out ${delay} infinite` }}>
          <path
            d={`M${elbow[0]} ${elbow[1] - 7} L${tool[0]} ${tool[1] - 5} L${tool[0]} ${tool[1] + 5} L${elbow[0]} ${elbow[1] + 7} Z`}
            fill="var(--surface-strong)"
            stroke="var(--steel-dark)"
            strokeWidth="1.5"
            strokeLinejoin="round"
          />
          <circle cx={elbow[0]} cy={elbow[1]} r="10" fill="var(--steel-dark)" />
          <circle cx={elbow[0]} cy={elbow[1]} r="4" style={{ fill: 'var(--c3)' }} />
          {/* tool head + welding sparks */}
          <rect x={tool[0] - 7} y={tool[1] - 2} width="14" height="16" rx="3" fill="var(--steel-dark)" />
          <rect x={tool[0] - 2} y={tool[1] + 14} width="4" height="8" rx="1" style={{ fill: 'var(--c2)' }} />
          <g style={{ animationDelay: delay }}>
            <circle className="anim-spark" cx={tool[0]} cy={tool[1] + 26} r="3.5" fill="#fde68a" style={{ animationDelay: delay }} />
            <circle className="anim-spark" cx={tool[0] - 6} cy={tool[1] + 24} r="1.8" fill="#fbbf24" style={{ animationDelay: '0.3s' }} />
            <circle className="anim-spark" cx={tool[0] + 6} cy={tool[1] + 23} r="1.6" fill="#38bdf8" style={{ animationDelay: '0.6s' }} />
          </g>
          {/* sensor */}
          <circle cx={(elbow[0] + tool[0]) / 2} cy={(elbow[1] + tool[1]) / 2 - 8} r="3" style={{ fill: 'var(--c1)' }} />
        </g>
      </g>
    </g>
  )
}

export default function FactoryIllustration({ className = '' }) {
  const id = useId()
  const { reducedMotion } = useTheme()
  const cars = [
    { variant: 'suv', tone: 'var(--c1)', delay: '0s', staticX: 60 },
    { variant: 'sedan', tone: 'var(--c3)', delay: '-4.3s', staticX: 250 },
    { variant: 'pickup', tone: 'var(--c2)', delay: '-8.6s', staticX: 450 },
  ]

  return (
    <svg
      viewBox="0 0 640 430"
      className={className}
      role="img"
      aria-label="Illustration of an automobile assembly line: robotic arms welding cars on a moving conveyor while sensors send data to an AI core"
    >
      <defs>
        <linearGradient id={`${id}-floor`} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" style={{ stopColor: 'var(--c1)', stopOpacity: 0.1 }} />
          <stop offset="1" style={{ stopColor: 'var(--c3)', stopOpacity: 0.02 }} />
        </linearGradient>
        <linearGradient id={`${id}-car1`} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" style={{ stopColor: 'var(--c1)' }} />
          <stop offset="1" style={{ stopColor: 'var(--c2)' }} />
        </linearGradient>
        <linearGradient id={`${id}-car2`} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" style={{ stopColor: 'var(--c3)' }} />
          <stop offset="1" style={{ stopColor: 'var(--c4)' }} />
        </linearGradient>
        <linearGradient id={`${id}-car3`} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" style={{ stopColor: 'var(--c2)' }} />
          <stop offset="1" style={{ stopColor: 'var(--c3)' }} />
        </linearGradient>
        <linearGradient id={`${id}-scan`} x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" style={{ stopColor: 'var(--c2)', stopOpacity: 0 }} />
          <stop offset=".5" style={{ stopColor: 'var(--c2)', stopOpacity: 0.35 }} />
          <stop offset="1" style={{ stopColor: 'var(--c2)', stopOpacity: 0 }} />
        </linearGradient>
        <radialGradient id={`${id}-core`} cx=".35" cy=".3" r=".8">
          <stop offset="0" stopColor="#fff" />
          <stop offset=".35" style={{ stopColor: 'var(--c1)' }} />
          <stop offset="1" style={{ stopColor: 'var(--c3)' }} />
        </radialGradient>
        <clipPath id={`${id}-belt`}>
          <rect x="24" y="180" width="592" height="200" />
        </clipPath>
      </defs>

      {/* factory hall: saw-tooth roof */}
      <path
        d="M24 200 V112 L84 82 V112 L144 82 V112 L204 82 V112 L264 82 V112 L324 82 V112 L384 82 V112 L444 82 V112 L504 82 V112 L564 82 V112 L616 86 V200"
        fill="var(--c1)"
        fillOpacity=".05"
        stroke="var(--c1)"
        strokeOpacity=".3"
        strokeWidth="1.5"
        strokeLinejoin="round"
      />
      {[84, 204, 324, 444, 564].map((wx) => (
        <rect key={wx} x={wx - 44} y="128" width="28" height="18" rx="4" fill="var(--c1)" fillOpacity=".12" />
      ))}
      <rect x="24" y="200" width="592" height="200" rx="18" fill={`url(#${id}-floor)`} />

      {/* data lines from sensors to the AI core */}
      <g fill="none" strokeWidth="1.6" strokeDasharray="4 8" className="anim-data">
        <path d="M226 208 C226 120 300 110 320 62" stroke="var(--c2)" />
        <path d="M414 208 C414 120 340 110 320 62" stroke="var(--c3)" />
        <path d="M120 360 C60 300 120 60 296 46" stroke="var(--c1)" strokeOpacity=".7" />
      </g>

      {/* AI core */}
      <g transform="translate(320 46)">
        <circle r="30" style={{ fill: 'var(--c2)' }} opacity=".12" className="anim-ping" />
        <circle r="20" fill={`url(#${id}-core)`} />
        <circle r="26" fill="none" style={{ stroke: 'var(--c3)' }} strokeOpacity=".5" strokeDasharray="3 5" className="anim-spin spin-self" />
        <text y="4" textAnchor="middle" fontSize="11" fontWeight="800" fill="#fff" fontFamily="inherit">
          AI
        </text>
      </g>

      {/* robotic arms behind the belt */}
      <RobotArm x={170} delay="0s" />
      <RobotArm x={470} mirror delay="-2.1s" />

      {/* conveyor belt */}
      <g>
        {[70, 190, 310, 430, 560].map((lx) => (
          <rect key={lx} x={lx} y="338" width="10" height="44" rx="3" fill="var(--steel)" />
        ))}
        <rect x="28" y="316" width="584" height="26" rx="13" fill="var(--steel-dark)" />
        <rect x="32" y="319" width="576" height="20" rx="10" fill="var(--steel)" />
        <line x1="44" y1="316" x2="596" y2="316" stroke="var(--steel-dark)" strokeWidth="3" strokeDasharray="12 8" className="anim-belt" />
        {Array.from({ length: 14 }).map((_, i) => (
          <circle key={i} cx={46 + i * 42} cy="329" r="6" fill="var(--steel-dark)" stroke="var(--surface-strong)" strokeWidth="1.5" />
        ))}
      </g>

      {/* cars riding the belt */}
      <g clipPath={`url(#${id}-belt)`}>
        {cars.map((car, i) => (
          <g key={car.variant} transform={`translate(${reducedMotion ? car.staticX : 0} 314)`}>
            <g className={reducedMotion ? '' : 'anim-car'} style={{ animationDelay: car.delay }}>
              <Car variant={car.variant} tone={car.tone} gradId={`${id}-car${i + 1}`} />
            </g>
          </g>
        ))}
      </g>

      {/* AI scanning beam */}
      <g clipPath={`url(#${id}-belt)`}>
        <rect x="0" y="190" width="90" height="140" fill={`url(#${id}-scan)`} className="anim-scan" />
      </g>

      {/* status lights on the line */}
      <g>
        {[
          [100, 'var(--risk-low-line)'],
          [320, 'var(--risk-med-line)'],
          [540, 'var(--risk-low-line)'],
        ].map(([sx, color], i) => (
          <g key={sx} transform={`translate(${sx} 398)`}>
            <rect x="-26" y="-9" width="52" height="18" rx="9" fill="var(--surface-strong)" stroke="var(--border)" />
            <circle cx="-14" cy="0" r="4" style={{ fill: color }} className={i === 1 ? 'anim-blink' : ''} />
            <rect x="-6" y="-2" width="24" height="4" rx="2" fill="var(--steel)" />
          </g>
        ))}
      </g>
    </svg>
  )
}
