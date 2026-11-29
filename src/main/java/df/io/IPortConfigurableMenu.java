package df.io;

/**
 * 支持 MEK 风格侧边接口管理面板的容器菜单统一契约。
 * 由通用电动多方块机器、焦炉与高炉菜单共同实现。
 */
public interface IPortConfigurableMenu {

    boolean supportsEnergyPort();

    PortMode getPortMode(MachinePortSlot slot);

    boolean isAutoEject();
}
