-- Pases de juego y productos (Robux). Solo funcionan los que tengan un ID en Config.PASES / Config.PRODUCTOS.
local MarketplaceService = game:GetService("MarketplaceService")
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Datos = require(script.Parent.Datos)

local Monetizacion = {}

function Monetizacion.tienePase(jugador: Player, nombre: string): boolean
	local sesion = Datos.sesion(jugador)
	return sesion ~= nil and sesion.pases[nombre] == true
end

-- ×2 si tiene el pase de Doble Monedas.
function Monetizacion.multiplicador(jugador: Player): number
	return if Monetizacion.tienePase(jugador, "dobleMonedas") then 2 else 1
end

local function comprobarPases(jugador: Player)
	local sesion = Datos.sesion(jugador)
	if not sesion then
		return
	end
	for nombre, pase in Config.PASES do
		if pase.id ~= 0 then
			local ok, tiene = pcall(function()
				return MarketplaceService:UserOwnsGamePassAsync(jugador.UserId, pase.id)
			end)
			if ok and tiene then
				sesion.pases[nombre] = true
			end
		end
	end
	local perfil = Datos.obtener(jugador)
	if perfil and sesion.pases.autoDorada then
		perfil.cosmeticos.dorada = true
	end
	Datos.enviar(jugador)
end

-- Monedas que da un producto: equivalen a X minutos de juego en el mejor pueblo.
function Monetizacion.monedasProducto(perfil: Datos.Perfil, minutos: number): number
	return math.floor(minutos * 120 * Datos.multiplicadorPueblo(perfil))
end

function Monetizacion.iniciar()
	Datos.Cargado:Connect(function(jugador)
		task.spawn(comprobarPases, jugador)
	end)
	MarketplaceService.PromptGamePassPurchaseFinished:Connect(function(jugador, idPase, comprado)
		if comprado then
			for nombre, pase in Config.PASES do
				if pase.id == idPase then
					local sesion = Datos.sesion(jugador)
					if sesion then
						sesion.pases[nombre] = true
					end
				end
			end
			comprobarPases(jugador)
		end
	end)
	MarketplaceService.ProcessReceipt = function(recibo)
		local jugador = Players:GetPlayerByUserId(recibo.PlayerId)
		local perfil = jugador and Datos.obtener(jugador)
		if not jugador or not perfil then
			return Enum.ProductPurchaseDecision.NotProcessedYet
		end
		if perfil.compras[recibo.PurchaseId] then
			return Enum.ProductPurchaseDecision.PurchaseGranted
		end
		for _, producto in Config.PRODUCTOS do
			if producto.id ~= 0 and producto.id == recibo.ProductId then
				Datos.sumarMonedas(jugador, Monetizacion.monedasProducto(perfil, producto.minutos))
				perfil.compras[recibo.PurchaseId] = true
				Datos.guardar(jugador)
				return Enum.ProductPurchaseDecision.PurchaseGranted
			end
		end
		return Enum.ProductPurchaseDecision.NotProcessedYet
	end
end

return Monetizacion
