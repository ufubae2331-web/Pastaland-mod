-- Punto de entrada del cliente: arranca la interfaz, los controles y los efectos.
local Cliente = script.Parent
local UI = Cliente:WaitForChild("UI")

require(Cliente:WaitForChild("Ajustes")).iniciar()
require(UI.Efectos).iniciar()
require(UI.Tienda).iniciar()
require(UI.Recompensas).iniciar()
require(UI.Lobby).iniciar()
require(UI.HUD).iniciar()
require(Cliente:WaitForChild("Conduccion")).iniciar()
require(Cliente:WaitForChild("Movimiento")).iniciar()
require(Cliente:WaitForChild("Ambiente")).iniciar()
require(Cliente:WaitForChild("MascotasVisual")).iniciar()
require(Cliente:WaitForChild("Guia")).iniciar()
