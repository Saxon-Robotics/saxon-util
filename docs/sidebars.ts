import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    {
      type: 'category',
      label: 'Getting Started',
      collapsed: false,
      items: ['intro', 'installation', 'getting-started', 'common-issues'],
    },
    {
      type: 'category',
      label: 'Core Concepts',
      collapsed: false,
      items: ['io-layer', 'subsystems', 'commands'],
    },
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
      label: 'Hardware',
      collapsed: false,
      items: ['hardware/talonfx', 'hardware/sparkmax', 'hardware/sensors', 'hardware/simulation'],
    },
    {
      type: 'category',
      label: 'Driver Controls',
      collapsed: false,
      items: ['controllers'],
    },
  ],
};

export default sidebars;
