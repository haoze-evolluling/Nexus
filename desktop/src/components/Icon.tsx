import { ICON_PATHS } from './iconPaths';

interface IconProps {
  name: string;
  size?: number;
  filled?: boolean;
  className?: string;
}

/**
 * 内联 SVG 图标，形状取自 Material Symbols Rounded（Apache 2.0）。
 * 不使用图标字体，避免随包分发数兆字体，同时保留与安卓端一致的图标语言。
 */
export function Icon({ name, size = 24, filled = false, className = '' }: IconProps) {
  const paths = ICON_PATHS[name];
  if (!paths) return null;
  const shape = filled ? paths.filled : paths.regular;

  return (
    <svg
      className={`icon${className ? ` ${className}` : ''}`}
      width={size}
      height={size}
      viewBox="0 -960 960 960"
      fill="currentColor"
      aria-hidden="true"
      focusable="false"
    >
      {shape.map((d, index) => (
        <path key={index} d={d} />
      ))}
    </svg>
  );
}
