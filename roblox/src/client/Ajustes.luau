-- Ajustes del jugador (se guardan en su perfil): volumen, gráficos bajos y temblor de pantalla.
local Lighting = game:GetService("Lighting")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Remotos = require(ReplicatedStorage:WaitForChild("Shared").Remotos)
local Estado = require(script.Parent.Estado)
local Sonidos = require(script.Parent.Sonidos)

local Ajustes = {
	valores = { musica = 0.6, efectos = 0.8, graficosBajos = false, temblor = true },
}

local cambio = Instance.new("BindableEvent")
Ajustes.Cambio = cambio.Event

local originales: { [Instance]: any } = {}

local function aplicarGraficos(bajos: boolean)
	-- Sin brillo, atmósfera ni sombras: va mucho más fluido en móviles viejos.
	for _, efecto in Lighting:GetChildren() do
		if efecto:IsA("BloomEffect") or efecto:IsA("SunRaysEffect") or efecto:IsA("DepthOfFieldEffect") then
			efecto.Enabled = not bajos
		elseif efecto:IsA("Atmosphere") then
			if originales[efecto] == nil then
				originales[efecto] = efecto.Density
			end
			efecto.Density = if bajos then 0 else originales[efecto]
		end
	end
	Lighting.GlobalShadows = not bajos
end

function Ajustes.aplicar()
	local v = Ajustes.valores
	Sonidos.volumen(v.musica, v.efectos)
	aplicarGraficos(v.graficosBajos)
	cambio:Fire()
end

local pendiente = false
function Ajustes.cambiar(clave: string, valor: any)
	(Ajustes.valores :: any)[clave] = valor
	Ajustes.aplicar()
	-- Se guarda un momento después para no mandar un mensaje por cada toque.
	if not pendiente then
		pendiente = true
		task.delay(1, function()
			pendiente = false
			Remotos.evento("Ajustes"):FireServer(Ajustes.valores)
		end)
	end
end

function Ajustes.iniciar()
	local cargados = false
	Estado.Cambio:Connect(function(clave)
		if clave == "datos" and not cargados and Estado.datos.ajustes then
			cargados = true
			for k, v in Estado.datos.ajustes do
				(Ajustes.valores :: any)[k] = v
			end
			Ajustes.aplicar()
		end
	end)
	Ajustes.aplicar()
end

return Ajustes
