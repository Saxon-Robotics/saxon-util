import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    'intro',
    'installation',
    'getting-started',
    'io-layer',
    {
      type: 'category',
      label: 'Mechanisms',
      collapsed: false,
      items: [
        'mechanisms/common',
        'mechanisms/roller',
        'mechanisms/pivot',
        'mechanisms/linear-system',
      ],
    },
    {
      type: 'category',
      label: 'Hardware and simulation',
      collapsed: false,
      items: ['hardware/talonfx', 'hardware/sparkmax', 'hardware/simulation', 'hardware/sensors'],
    },
    'subsystems',
    'commands',
    'controllers',
  ],
};

export default sidebars;
