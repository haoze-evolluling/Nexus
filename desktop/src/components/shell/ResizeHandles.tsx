import type { ResizeEdge } from '../../hooks/useWindowFrame';

interface ResizeHandlesProps {
  beginResize: (edge: ResizeEdge) => void;
}

const EDGES: ResizeEdge[] = [
  'North',
  'South',
  'East',
  'West',
  'NorthEast',
  'NorthWest',
  'SouthEast',
  'SouthWest',
];

const MODIFIERS: Record<ResizeEdge, string> = {
  North: 'n',
  South: 's',
  East: 'e',
  West: 'w',
  NorthEast: 'ne',
  NorthWest: 'nw',
  SouthEast: 'se',
  SouthWest: 'sw',
};

export function ResizeHandles({ beginResize }: ResizeHandlesProps) {
  return (
    <>
      {EDGES.map((edge) => (
        <div
          key={edge}
          className={`resize-handle resize-handle--${MODIFIERS[edge]}`}
          aria-hidden="true"
          onPointerDown={(event) => {
            event.preventDefault();
            beginResize(edge);
          }}
        />
      ))}
    </>
  );
}
